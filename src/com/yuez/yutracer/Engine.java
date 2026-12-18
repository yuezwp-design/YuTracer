package com.yuez.yutracer;
import java.util.*;

class SimResult {
    boolean ok=false; String reason=""; ArrayList<String> hops=new ArrayList<String>();
    String natInfo=""; int ttl=64;
    // D4 structured fault: rendering text is not the attribution.
    String faultDevice="",faultIface="",faultCode="",direction="forward";
    boolean reachedDestination=false;
    SimResult fail(String r){ok=false;reason=r;return this;}
    SimResult failAt(String r,String dev,String iface,String code){
        faultDevice=dev==null?"":dev;faultIface=iface==null?"":iface;
        faultCode=code==null?"":code;return fail(r);}
}
class RouteEntry { String net,mask,nextHop,iface,code; int metric;
    RouteEntry(String n,String m,String nh,String i,String c,int met){net=n;mask=m;nextHop=nh;iface=i;code=c;metric=met;} }

class Engine {
    Project p; Engine(Project p){this.p=p;}

    static String autoCable(Device a,Device b){
        boolean aDte=a.isEnd()||a.type==DevType.ROUTER||a.type==DevType.ASA;
        boolean bDte=b.isEnd()||b.type==DevType.ROUTER||b.type==DevType.ASA;
        return aDte==bDte?"cross":"straight";
    }
    boolean cableOk(Link l){if("fiber".equals(l.cable))return true;
        if("console".equals(l.cable))return false; // management cable, carries no data traffic
        if("serial".equals(l.cable)){Device a=p.dev(l.aDev),b=p.dev(l.bDev);
            return a!=null&&b!=null&&a.isRouterLike()&&b.isRouterLike()
                &&l.aIf.startsWith("Serial")&&l.bIf.startsWith("Serial");}
        if(l.aIf.startsWith("Serial")||l.bIf.startsWith("Serial"))return false;
        Device a=p.dev(l.aDev),b=p.dev(l.bDev);if(a==null||b==null)return false;
        return autoCable(a,b).equals(l.cable);}
    boolean linkUp(Link l){Device a=p.dev(l.aDev),b=p.dev(l.bDev);if(a==null||b==null)return false;
        Iface fa=a.iface(l.aIf),fb=b.iface(l.bIf);if(fa==null||fb==null)return false;
        // subinterface rides on parent
        if(fa.parent.length()>0){Iface par=a.iface(fa.parent);if(par==null||!par.up)return false;}
        if(fb.parent.length()>0){Iface par=b.iface(fb.parent);if(par==null||!par.up)return false;}
        return fa.up&&fb.up&&cableOk(l);}
    String linkDownReason(Link l){Device a=p.dev(l.aDev),b=p.dev(l.bDev);
        if(a==null||b==null)return "链路设备不存在";
        Iface fa=a.iface(l.aIf),fb=b.iface(l.bIf);
        if("console".equals(l.cable))return "Console 线是管理线，不通数据流量（配设备请双击进 CLI）";
        if("serial".equals(l.cable)&&!cableOk(l))return "串行线两端都必须是路由器 Serial 口（DCE 端配 clock rate）";
        if((l.aIf.startsWith("Serial")||l.bIf.startsWith("Serial"))&&!cableOk(l))return "Serial 口必须用串行线连接对端 Serial 口";
        if(!cableOk(l))return "线缆类型错误（应使用"+("cross".equals(autoCable(a,b))?"交叉线":"直通线")+"，或改用光纤/自动）";
        if(fa!=null&&!fa.up)return a.name+" 接口 "+fa.name+" 未开启（shutdown，需 no shutdown）";
        if(fb!=null&&!fb.up)return b.name+" 接口 "+fb.name+" 未开启（shutdown，需 no shutdown）";
        return "链路未连通";}

    // vlan tag carried when leaving iface; -1 = cannot leave with given vlan; 0 = untagged/plain
    boolean vlanExists(Device d,int v){return v==1||d.vlans.containsKey(v);}
    int vlanOnLeave(Device d,Iface f,int vlan){
        if(d.type==DevType.SWITCH&&!f.routed){
            if("trunk".equals(f.swMode)){int v=vlan==0?f.nativeVlan:vlan;
                if(!vlanExists(d,v))return -1;
                if(!f.trunkAllowed.isEmpty()&&!f.trunkAllowed.contains(v))return -1;
                return v;} // native vlan leaves untagged; tag kept in sim for checking
            if("access".equals(f.swMode)||f.swMode.length()==0){
                if(!vlanExists(d,f.accessVlan))return -1;
                if(vlan!=0&&vlan!=f.accessVlan)return -1;return f.accessVlan;}
            return vlan;}
        if(f.dot1q>0){if(vlan!=0&&vlan!=f.dot1q)return -1;return f.dot1q;}
        return vlan;
    }
    int vlanOnEnter(Device d,Iface f,int vlan){
        if(d.type==DevType.SWITCH&&!f.routed){
            if("trunk".equals(f.swMode)){int v=vlan==0?f.nativeVlan:vlan;
                if(!vlanExists(d,v))return -1;
                if(!f.trunkAllowed.isEmpty()&&!f.trunkAllowed.contains(v))return -1;return v;}
            if(!vlanExists(d,f.accessVlan))return -1;
            if(vlan!=0&&vlan!=f.accessVlan)return -1;return f.accessVlan;}
        if(f.dot1q>0){return vlan==f.dot1q?vlan:-1;}
        return vlan;
    }
    // SVI (interface VlanN) is up/up only when the VLAN exists and at
    // least one member port (access in VLAN, or trunk carrying it) is up.
    boolean sviActive(Device d,Iface f){
        if(!f.name.startsWith("Vlan"))return f.up;
        int v;try{v=Integer.parseInt(f.name.substring(4));}catch(Exception e){return false;}
        if(!f.up||!vlanExists(d,v))return false;
        for(Iface m:d.ifaces){if(m==f||m.name.startsWith("Vlan")||m.routed)continue;
            boolean member="trunk".equals(m.swMode)
                ?(m.trunkAllowed.isEmpty()||m.trunkAllowed.contains(v))
                :m.accessVlan==v;
            if(!member)continue;
            Link l=p.linkOf(d.id,m.name);
            if(l!=null&&linkUp(l))return true;}
        return false;}
    // D-1: effective state = admin up AND physical link up, so
    // list_interfaces / show ip interface brief / routing table
    // agree. An unconnected interface is down/down and its
    // connected route is NOT installed. Virtual interfaces
    // (Loopback, SVI, WRT LAN, radio) have no cable to check.
    boolean ifaceUpEff(Device d,Iface f){
        if(f.name.startsWith("Vlan"))return sviActive(d,f);
        if(!f.up)return false;
        if(f.parent.length()>0){Iface par=d.iface(f.parent);
            return par!=null&&ifaceUpEff(d,par);}
        if(f.name.startsWith("Loopback")||f.name.equals("LAN")
            ||f.name.startsWith("Dot11"))return true;
        if(f.name.startsWith("Wireless")){
            if(d.wifiSsid.length()==0)return false;
            for(Device w:p.devices)
                if(w!=d&&(w.type==DevType.AP||w.type==DevType.WIRELESS)
                    &&w.ssid.equals(d.wifiSsid))return true;
            return false;}
        Link l=p.linkOf(d.id,f.name);
        return l!=null&&linkUp(l);}

    // D2 one interface-state model for every surface
    // (get_device_config/list_interfaces/show/inspect/set_interface).
    static class IfaceState {
        boolean adminUp,effectiveUp,inactive;
        String reason="ok",mode="physical",trunkAllowed="";
        int vlan=0;
        String text(){
            String st=effectiveUp?"up":"down";
            if(!adminUp)st+="（未开启，shutdown，需 no shutdown）";
            else if(!effectiveUp)st+="（管理 up，"+reasonText()+"）";
            if(mode.equals("access"))st+=" access vlan "+vlan
                +(inactive?"（inactive：VLAN 不存在）":"");
            else if(mode.equals("trunk"))st+=" trunk native="+vlan
                +" allowed="+trunkAllowed
                +(inactive?"（inactive：native VLAN 不存在）":"");
            else if(mode.equals("svi"))st+=" svi vlan "+vlan
                +(inactive?"（inactive）":"");
            else if(mode.equals("routed"))st+=" routed";
            return st;}
        String reasonText(){
            if(reason.equals("unconnected"))return "未连线，down/down";
            if(reason.equals("peer-down"))return "对端 shutdown/链路 down，down/down";
            if(reason.equals("wrong-cable"))return "线缆类型错误，down/down";
            if(reason.equals("svi-inactive"))return "SVI inactive，down/down";
            if(reason.equals("wireless-unassociated"))return "无线未关联，down/down";
            if(reason.equals("parent-down"))return "父接口 down，down/down";
            return reason;}
    }
    String trunkAllowedText(Iface f){
        if(f.trunkAllowed.isEmpty())return "all";
        if(f.trunkAllowed.size()==1&&f.trunkAllowed.contains(-1))return "none";
        StringBuilder b=new StringBuilder();
        for(Integer v:f.trunkAllowed){if(v<0)continue;
            if(b.length()>0)b.append(",");b.append(v);}
        return b.length()>0?b.toString():"none";}
    IfaceState ifaceState(Device d,Iface f){
        IfaceState st=new IfaceState();st.adminUp=f.up;
        st.effectiveUp=ifaceUpEff(d,f);
        if(f.name.startsWith("Vlan")){st.mode="svi";
            st.vlan=parseVlanNum(f.name);
            st.inactive=!vlanExists(d,st.vlan)||!sviActive(d,f);
            if(!f.up)st.reason="shutdown";
            else if(!st.effectiveUp)st.reason="svi-inactive";
            return st;}
        if(d.type==DevType.SWITCH&&!f.routed){
            if("trunk".equals(f.swMode)){st.mode="trunk";
                st.vlan=f.nativeVlan;st.trunkAllowed=trunkAllowedText(f);
                st.inactive=!vlanExists(d,f.nativeVlan);}
            else{st.mode="access";st.vlan=f.accessVlan;
                st.inactive=!vlanExists(d,f.accessVlan);}}
        else if(f.routed)st.mode="routed";
        else if(f.dot1q>0){st.mode="dot1q";st.vlan=f.dot1q;}
        if(!f.up){st.reason="shutdown";return st;}
        if(st.effectiveUp){st.reason="ok";return st;}
        if(f.parent.length()>0){st.reason="parent-down";return st;}
        if(f.name.startsWith("Wireless")){st.reason="wireless-unassociated";return st;}
        Link l=p.linkOf(d.id,f.name);
        if(l==null){st.reason="unconnected";return st;}
        if(!cableOk(l)){st.reason="wrong-cable";return st;}
        st.reason="peer-down";return st;}
    // D4/D7 one static-route state for routes/show/verify/ping.
    static class StaticState {
        boolean installed;String code="",detail="",exit="";
    }
    StaticState staticRouteState(Device d,RouteCfg r){
        StaticState st=new StaticState();st.exit=r.iface;
        Iface xf=r.iface.length()>0?d.iface(r.iface):null;
        Iface cf=r.nextHop.length()>0?connectedIfaceFor(d,r.nextHop):null;
        if(st.exit.length()==0&&cf!=null)st.exit=cf.name;
        Device owner=r.nextHop.length()>0?deviceByIp(r.nextHop):null;
        if(r.nextHop.length()==0&&r.iface.length()==0){
            st.code="no-next-hop-or-exit";
            st.detail="既无下一跳也无出口接口";return st;}
        if(r.iface.length()>0&&xf==null){
            st.code="exit-not-found";
            st.detail="出口接口 "+r.iface+" 不存在";return st;}
        Iface use=xf!=null?xf:cf;
        if(use!=null&&!use.up){st.code="exit-shutdown";
            st.detail="接口 "+use.name+" 未开启（shutdown，需 no shutdown）";return st;}
        if(use!=null&&!ifaceUpEff(d,use)){st.code="exit-down";
            st.detail="接口 "+use.name+" 未连线/链路 down";return st;}
        if(r.nextHop.length()>0&&cf==null){
            Iface sf=null;
            for(Iface f:d.ifaces)if(f.hasIp()
                &&Ip.inSubnet(r.nextHop,f.ip,f.mask)){sf=f;break;}
            if(sf!=null&&xf==null){st.exit=sf.name;
                st.code=sf.up?"exit-down":"exit-shutdown";
                st.detail="接口 "+sf.name+(sf.up?" 未连线/链路 down":" 未开启（shutdown，需 no shutdown）");
                return st;}
            st.code="next-hop-not-connected";
            st.detail="下一跳 "+r.nextHop+" 非直连/不可达";return st;}
        if(r.nextHop.length()>0&&xf!=null&&cf!=null&&xf!=cf){
            st.code="exit-next-hop-mismatch";
            st.detail="出口接口 "+xf.name+" 与下一跳 "+r.nextHop
                +" 所在直连接口 "+cf.name+" 不一致";return st;}
        if(owner!=null&&owner.isEnd()){st.code="next-hop-terminal";
            st.detail="下一跳 "+r.nextHop+" 是终端 "+owner.name+"，不能转发";
            return st;}
        if(owner==null&&r.nextHop.length()>0){
            // Installed in IOS terms (recursive lookup can still be
            // configured), but forwarding will fail at ARP/next-hop;
            // verify/ping name it precisely instead of hiding it.
            st.installed=true;st.code="next-hop-missing";
            st.detail="下一跳 "+r.nextHop+" 不存在（直连网段内没有设备配置该地址）";
            return st;}
        st.installed=true;st.code="installed";st.detail="已装表";return st;}
    static int parseVlanNum(String n){try{return Integer.parseInt(n.substring(4));}catch(Exception e){return 0;}}
    static class L2Hit{Device dev;Iface iface;int vlan;ArrayList<String> path=new ArrayList<String>();}
    // BFS over L2: from (srcDev,srcIface) can we reach target device interface (targetIp owner) ?
    // Returns hit or null; failReason filled with best guess.
    L2Hit l2Reach(Device src,Iface srcIf,String targetIp,String[] failReason){
        Device owner=null;Iface ownerIf=null;
        for(Device d:p.devices)for(Iface f:d.ifaces)if(f.hasIp()&&f.ip.equals(targetIp)){owner=d;ownerIf=f;}
        if(owner==null)for(Device d:p.devices)for(Iface f:d.ifaces)
            if(f.standbyIp.equals(targetIp)&&ifaceUpEff(d,f)){owner=d;ownerIf=f;}
        if(owner==null){failReason[0]="目标 IP "+targetIp+" 不存在（没有设备配置该地址）";return null;}
        if(owner==src&&ownerIf==srcIf){
            if(!ifaceUpEff(src,srcIf)){IfaceState st=ifaceState(src,srcIf);
                failReason[0]=src.name+" 接口 "+srcIf.name+" "+st.text();
                return null;}
            L2Hit h=new L2Hit();h.dev=owner;h.iface=ownerIf;return h;}
        // D4 packet order: source/egress fault is reported before any
        // target-side state. Owner shutdown is only diagnosed when the
        // frame actually reaches the owner link (linkDownReason below).
        if(srcIf!=null&&!ifaceUpEff(src,srcIf)){
            IfaceState st=ifaceState(src,srcIf);
            failReason[0]=src.name+" 接口 "+srcIf.name+" "+st.text()
                +"，报文无法从源接口发出";
            return null;}
        class St{Device d;Iface via;int vlan;ArrayList<String> path;}
        class Cand{int score;int depth;String reason;
            Cand(int sc,int de,String r){score=sc;depth=de;reason=r;}}
        ArrayList<Cand> cands=new ArrayList<Cand>();
        ArrayDeque<St> q=new ArrayDeque<St>();HashSet<String> seen=new HashSet<String>();
        St s0=new St();s0.d=src;s0.via=srcIf;
        s0.vlan=srcIf.dot1q>0?srcIf.dot1q
            :(srcIf.name.startsWith("Vlan")?parseVlanNum(srcIf.name):0);
        s0.path=new ArrayList<String>();s0.path.add(src.name);
        q.add(s0);seen.add(src.id+"|"+srcIf.name+"|"+s0.vlan);
        while(!q.isEmpty()){St cur=q.poll();
            ArrayList<Iface> exits=new ArrayList<Iface>();
            if(cur.d.type==DevType.SWITCH||cur.d.type==DevType.HUB
                ||cur.d.type==DevType.CLOUD||cur.d.type==DevType.AP)exits.addAll(cur.d.ifaces);
            else if(cur.d.type==DevType.WIRELESS){
                if(cur.path.size()==1)exits.add(cur.via);
                else{Iface lan=cur.d.iface("LAN");if(lan!=null)exits.add(lan);}}
            else exits.add(cur.via);
            {
                Device assoc=null;Iface assocIf=null;
                if(cur.d.type==DevType.LAPTOP&&cur.d.wifiSsid.length()>0){
                    for(Device w:p.devices){
                        if(w==cur.d)continue;
                        if((w.type==DevType.AP||w.type==DevType.WIRELESS)
                            &&w.ssid.equals(cur.d.wifiSsid)
                            &&("开放".equals(w.wifiSecurity)||"WPA2".equals(w.wifiSecurity)
                                ?w.wifiPassword.equals(cur.d.wifiPassword):true)){
                            assoc=w;assocIf=w.type==DevType.AP?w.iface("Dot11Radio0"):w.iface("LAN");break;}}}
                else if(cur.d.type==DevType.AP||cur.d.type==DevType.WIRELESS){
                    for(Device w:p.devices)if(w.type==DevType.LAPTOP
                        &&cur.d.ssid.equals(w.wifiSsid)
                        &&("开放".equals(cur.d.wifiSecurity)||cur.d.wifiPassword.equals(w.wifiPassword))){
                        assoc=w;assocIf=w.iface("Wireless0");break;}}
                if(assoc!=null&&assocIf!=null){
                    if(assoc==owner){L2Hit h=new L2Hit();h.dev=owner;h.iface=ownerIf;h.vlan=cur.vlan;
                        h.path=new ArrayList<String>(cur.path);h.path.add(owner.name);return h;}
                    boolean bridge=assoc.type==DevType.AP||assoc.type==DevType.WIRELESS;
                    String key=assoc.id+"|wifi|"+cur.vlan;
                    if(bridge&&!seen.contains(key)){seen.add(key);
                        St ns=new St();ns.d=assoc;ns.via=assocIf;ns.vlan=cur.vlan;
                        ns.path=new ArrayList<String>(cur.path);ns.path.add(assoc.name);q.add(ns);}}
                else if(cur.d.type==DevType.LAPTOP&&cur.via!=null
                        &&cur.via.name.startsWith("Wireless")
                        &&cur.d.wifiSsid.length()>0)
                    cands.add(new Cand(90,cur.path.size(),
                        "无线未关联：没有 SSID「"+cur.d.wifiSsid+"」的 AP/无线路由器，或加密密码不匹配"));
            }
            for(Iface ex:exits){
                if(ex.name.startsWith("Vlan"))continue;
                if(ex.name.startsWith("Dot11")||ex.name.startsWith("Wireless"))continue;
                if(cur.d.type==DevType.SWITCH&&ex==cur.via&&cur.path.size()>1)continue;
                String physName=ex.parent.length()>0?ex.parent:ex.name;
                Link l=p.linkOf(cur.d.id,physName);if(l==null)continue;
                int otherId=l.aDev==cur.d.id?l.bDev:l.aDev;
                String otherIfName=l.aDev==cur.d.id?l.bIf:l.aIf;
                Device other=p.dev(otherId);if(other==null)continue;
                Iface otherIf=other.iface(otherIfName);if(otherIf==null)continue;
                boolean bridgePeer=other.type==DevType.SWITCH||other.type==DevType.HUB
                    ||other.type==DevType.CLOUD||other.type==DevType.AP
                    ||other.type==DevType.WIRELESS;
                // Relevance: owner link > bridge toward owner > the
                // source's own first hop > unrelated end-device branch.
                // An unrelated shutdown/access port must never overwrite
                // the trunk/VLAN fault on the path toward the owner.
                int score=other==owner?100:(bridgePeer?70:
                    (cur.path.size()==1&&ex==cur.via?60:10));
                int vOut=vlanOnLeave(cur.d,ex,cur.vlan);
                if(vOut<0){int want="trunk".equals(ex.swMode)?(cur.vlan==0?ex.nativeVlan:cur.vlan):ex.accessVlan;
                    String why=cur.d.type==DevType.SWITCH&&!vlanExists(cur.d,want)
                        ?"VLAN 不通："+cur.d.name+" 上 VLAN "+want+" 不存在（已被删除或未创建），接口 "+ex.name+" 处于 inactive，转发已停止"
                        :"VLAN 不通："+cur.d.name+" 接口 "+ex.name+" 不允许 VLAN "+cur.vlan+" 通过（检查 access/trunk allowed/native 配置）";
                    cands.add(new Cand(score,cur.path.size(),why));continue;}
                if(!linkUp(l)){cands.add(new Cand(score,cur.path.size(),
                    linkDownReason(l)));continue;}
                ArrayList<Iface> cand=new ArrayList<Iface>();cand.add(otherIf);
                for(Iface f:other.ifaces)if(f.parent.equalsIgnoreCase(otherIfName))cand.add(f);
                boolean entered=false;
                for(Iface cf:cand){
                    int vIn=vlanOnEnter(other,cf,vOut);
                    if(vIn<0){if(cf.dot1q>0||other.type==DevType.SWITCH)
                        cands.add(new Cand(score,cur.path.size(),
                            "VLAN 不通："+other.name+" 接口 "+cf.name+" 与 VLAN "+vOut+" 不匹配（检查 access vlan / trunk allowed / dot1Q）"));
                        continue;}
                    entered=true;
                    if(other==owner&&(cf==ownerIf
                        ||(ownerIf.name.startsWith("Vlan")&&vIn==parseVlanNum(ownerIf.name)))){
                        if(ownerIf.name.startsWith("Vlan")&&!sviActive(owner,ownerIf)){
                            cands.add(new Cand(100,cur.path.size()+1,
                                owner.name+" 接口 "+ownerIf.name+" down/down：VLAN "
                                +ownerIf.name.substring(4)+" 不存在或没有活动成员端口"));
                            continue;}
                        L2Hit h=new L2Hit();h.dev=other;h.iface=ownerIf;h.vlan=vIn;
                        h.path=new ArrayList<String>(cur.path);h.path.add(other.name);return h;}
                    boolean bridge=other.type==DevType.SWITCH||other.type==DevType.HUB
                        ||other.type==DevType.CLOUD||other.type==DevType.AP||
                        (other.type==DevType.WIRELESS&&cf.name.equals("LAN"));
                    if(bridge){String key=other.id+"|"+cf.name+"|"+vIn;
                        if(!seen.contains(key)){seen.add(key);St ns=new St();ns.d=other;ns.via=cf;ns.vlan=vIn;
                            ns.path=new ArrayList<String>(cur.path);ns.path.add(other.name);q.add(ns);}}
                }
                if(!entered&&other==owner&&cands.isEmpty())
                    cands.add(new Cand(100,cur.path.size(),
                        owner.name+" 接口 "+ownerIf.name+" 未能接收该 VLAN 报文"));
            }
        }
        if(cands.isEmpty()){
            failReason[0]="二层不可达：从 "+src.name+" "+srcIf.name
                +" 没有到达 "+owner.name+"（"+targetIp+"）的二层路径（检查连线、VLAN 与端口状态）";
            return null;}
        Collections.sort(cands,new Comparator<Cand>(){
            public int compare(Cand a,Cand b){
                if(a.score!=b.score)return b.score-a.score;
                return b.depth-a.depth;}});
        Cand best=cands.get(0);
        if(best.score<50){
            LinkedHashSet<String> uniq=new LinkedHashSet<String>();
            for(Cand c:cands)uniq.add(c.reason);
            StringBuilder b=new StringBuilder("二层不可达：从 ")
                .append(src.name).append(" 没有到达 ").append(owner.name)
                .append(" 的二层路径；候选断点：");
            int n=0;for(String r:uniq){if(n++>0)b.append("；");
                if(n>3){b.append("等");break;}b.append(r);}
            failReason[0]=b.toString();return null;}
        failReason[0]=best.reason;return null;
    }

    // all devices reachable at L2 from src iface (for DHCP broadcast / MAC table)
    ArrayList<Device> l2Neighbors(Device src,Iface srcIf){
        ArrayList<Device> out=new ArrayList<Device>();
        for(Device d:p.devices){if(d==src)continue;for(Iface f:d.ifaces){if(!f.hasIp())continue;
            String[] fr=new String[1];if(l2Reach(src,srcIf,f.ip,fr)!=null){out.add(d);break;}}}
        // also devices without IP but directly L2 (server before ip?) skip
        return out;
    }

    ArrayList<RouteEntry> routes(Device d){
        ArrayList<RouteEntry> out=new ArrayList<RouteEntry>();
        for(Iface f:d.ifaces)if(f.hasIp()&&ifaceUpEff(d,f)&&ifacePhysUp(d,f))
            out.add(new RouteEntry(Ip.network(f.ip,f.mask),f.mask,"",f.name,"C",0));
        for(RouteCfg r:d.staticRoutes){
            StaticState st=staticRouteState(d,r);
            if(!st.installed)continue;
            out.add(new RouteEntry(r.net,r.mask,r.nextHop,st.exit,"S",1));
        }
        out.addAll(dynamicRoutes(d));
        return out;
    }
    boolean ifacePhysUp(Device d,Iface f){return ifaceUpEff(d,f);}
    Iface connectedIfaceFor(Device d,String ip){
        for(Iface f:d.ifaces)if(f.hasIp()&&ifacePhysUp(d,f)&&Ip.inSubnet(ip,f.ip,f.mask))return f;return null;}
    static int adminDistance(String code){
        if(code.equals("C"))return 0;
        if(code.equals("S"))return 1;
        if(code.equals("D"))return 90;   // EIGRP
        if(code.equals("O"))return 110;  // OSPF
        if(code.equals("R"))return 120;  // RIP
        return 200;}
    RouteEntry lookup(Device d,String dstIp){
        RouteEntry best=null;int bestLen=-1;
        for(RouteEntry r:routes(d)){if(Ip.inSubnet(dstIp,r.net,r.mask)){
            int len=Ip.prefixLen(r.mask);
            boolean better=len>bestLen||(len==bestLen&&best!=null
                &&(adminDistance(r.code)<adminDistance(best.code)
                ||(adminDistance(r.code)==adminDistance(best.code)
                    &&r.metric<best.metric)));
            if(better){best=r;bestLen=len;}}}
        return best;
    }

    // router adjacency: pairs sharing subnet via L2
    static class Adj{Device a,b;Iface aIf,bIf;String subnet,mask;}
    ArrayList<Adj> routerAdjacency(){
        ArrayList<Adj> out=new ArrayList<Adj>();
        ArrayList<Device> routers=new ArrayList<Device>();
        for(Device d:p.devices)if(d.canRoute())routers.add(d); // incl. L3 switch ip routing
        for(int i=0;i<routers.size();i++)for(int j=i+1;j<routers.size();j++){
            Device a=routers.get(i),b=routers.get(j);
            for(Iface fa:a.ifaces)if(fa.hasIp()&&fa.up)for(Iface fb:b.ifaces)if(fb.hasIp()&&fb.up){
                if(Ip.inSubnet(fb.ip,fa.ip,fa.mask)&&Ip.inSubnet(fa.ip,fb.ip,fb.mask)){
                    String[] fr=new String[1];
                    if(l2Reach(a,fa,fb.ip,fr)!=null){Adj ad=new Adj();ad.a=a;ad.b=b;ad.aIf=fa;ad.bIf=fb;
                        ad.subnet=Ip.network(fa.ip,fa.mask);ad.mask=fa.mask;out.add(ad);}}}}
        return out;
    }
    boolean ripCovers(Device d,String subnet){if(!d.ripOn)return false;
        for(String n:d.ripNets){String m=Ip.classfulMask(n);
            if(Ip.inSubnet(subnet,n,m))return true;
            for(Iface f:d.ifaces)if(f.hasIp()&&Ip.inSubnet(f.ip,n,m)
                &&Ip.network(f.ip,f.mask).equals(subnet))return true;}
        return false;}
    boolean ripOnIface(Device d,Iface f){if(!d.ripOn||!f.hasIp())return false;
        if(d.ripPassive.contains(f.name))return false;
        for(String n:d.ripNets)if(Ip.inSubnet(f.ip,n,Ip.classfulMask(n)))return true;
        return false;}
    boolean eigrpOnIface(Device d,Iface f){if(!d.eigrpOn||!f.hasIp())return false;
        for(String[] n:d.eigrpNets)if(Ip.wildcardMatch(f.ip,n[0],n[1]))return true;
        return false;}
    boolean ospfCovers(Device d,String subnet,int[] areaOut){if(!d.ospfOn)return false;
        for(OspfNet o:d.ospfNets){for(Iface f:d.ifaces)if(f.hasIp()&&ifaceUpEff(d,f)
            &&Ip.network(f.ip,f.mask).equals(subnet)
            &&Ip.wildcardMatch(f.ip,o.net,o.wild)){areaOut[0]=o.area;return true;}}return false;}

    ArrayList<RouteEntry> dynamicRoutes(Device target){
        ArrayList<RouteEntry> result=new ArrayList<RouteEntry>();
        ArrayList<Adj> adjs=routerAdjacency();
        // RIP: Bellman-Ford over routers
        if(target.ripOn){
            HashMap<Integer,HashMap<String,RouteEntry>> table=new HashMap<Integer,HashMap<String,RouteEntry>>();
            HashMap<Integer,Device> byId=new HashMap<Integer,Device>();
            for(Device d:p.devices)if(d.isRouterLike()){byId.put(d.id,d);table.put(d.id,new HashMap<String,RouteEntry>());}
            for(Device d:byId.values())for(Iface f:d.ifaces)if(f.hasIp()&&ifaceUpEff(d,f))
                table.get(d.id).put(Ip.network(f.ip,f.mask)+"/"+f.mask,
                    new RouteEntry(Ip.network(f.ip,f.mask),f.mask,"",f.name,
                        ripCovers(d,Ip.network(f.ip,f.mask))?"C":"C-",0));
            for(int iter=0;iter<16;iter++){boolean changed=false;
                for(Adj ad:adjs){
                    if(!ripOnIface(ad.a,ad.aIf)||!ripOnIface(ad.b,ad.bIf))continue;
                    changed|=ripExchange(table,ad.a,ad.b,ad.aIf,ad.bIf);
                    changed|=ripExchange(table,ad.b,ad.a,ad.bIf,ad.aIf);}
                if(!changed)break;}
            HashMap<String,RouteEntry> mine=table.get(target.id);
            if(mine!=null)for(RouteEntry r:mine.values())if("R".equals(r.code)&&r.metric<16)result.add(r);
        }
        // OSPF: Dijkstra from target over ospf adjacencies, then routes to remote subnets
        if(target.ospfOn){
            HashMap<Integer,Integer> dist=new HashMap<Integer,Integer>();
            HashMap<Integer,Adj> prev=new HashMap<Integer,Adj>(); // adj used to reach node, oriented from prev node
            HashMap<Integer,Device> prevNode=new HashMap<Integer,Device>();
            PriorityQueue<int[]> pq=new PriorityQueue<int[]>(new Comparator<int[]>(){public int compare(int[] x,int[] y){return x[1]-y[1];}});
            dist.put(target.id,0);pq.add(new int[]{target.id,0});
            HashSet<Integer> done=new HashSet<Integer>();
            while(!pq.isEmpty()){int[] cur=pq.poll();if(done.contains(cur[0]))continue;done.add(cur[0]);
                Device cd=p.dev(cur[0]);if(cd==null)continue;
                for(Adj ad:adjs){Device nb=null;
                    if(ad.a==cd)nb=ad.b;else if(ad.b==cd)nb=ad.a;else continue;
                    int[] aa=new int[1],ab=new int[1];
                    if(!ospfCovers(ad.a,ad.subnet,aa)||!ospfCovers(ad.b,ad.subnet,ab))continue;
                    if(aa[0]!=ab[0])continue;
                    int nd=cur[1]+10;
                    if(!dist.containsKey(nb.id)||nd<dist.get(nb.id)){dist.put(nb.id,nd);prev.put(nb.id,ad);prevNode.put(nb.id,cd);
                        pq.add(new int[]{nb.id,nd});}}}
            // for each reached router, its connected subnets not local to target become O routes
            HashSet<String> have=new HashSet<String>();
            for(Iface f:target.ifaces)if(f.hasIp())have.add(Ip.network(f.ip,f.mask)+"/"+f.mask);
            for(Map.Entry<Integer,Integer> e:dist.entrySet()){if(e.getKey()==target.id)continue;
                Device rd=p.dev(e.getKey());if(rd==null)continue;
                // first hop from target toward rd
                int node=e.getKey();Adj firstAdj=null;Device hopDev=null;
                while(prevNode.containsKey(node)){firstAdj=prev.get(node);hopDev=prevNode.get(node);
                    if(hopDev==target)break;node=hopDev.id;}
                if(firstAdj==null)continue;
                String nhIp,egress;
                if(firstAdj.a==target){nhIp=firstAdj.bIf.ip;egress=firstAdj.aIf.name;}
                else{nhIp=firstAdj.aIf.ip;egress=firstAdj.bIf.name;}
                for(Iface f:rd.ifaces)if(f.hasIp()&&ifaceUpEff(rd,f)
                    &&ospfCovers(rd,Ip.network(f.ip,f.mask),new int[1])){
                    String key=Ip.network(f.ip,f.mask)+"/"+f.mask;
                    if(have.contains(key))continue;have.add(key);
                    result.add(new RouteEntry(Ip.network(f.ip,f.mask),f.mask,nhIp,egress,"O",e.getValue()));}}
        }
        if(target.eigrpOn){
            HashMap<Integer,HashMap<String,RouteEntry>> table=new HashMap<Integer,HashMap<String,RouteEntry>>();
            for(Device d:p.devices)if(d.isRouterLike()&&d.eigrpOn&&d.eigrpAs==target.eigrpAs){
                HashMap<String,RouteEntry> t=new HashMap<String,RouteEntry>();
                for(Iface f:d.ifaces)if(f.hasIp()&&ifaceUpEff(d,f))
                    t.put(Ip.network(f.ip,f.mask)+"/"+f.mask,new RouteEntry(
                        Ip.network(f.ip,f.mask),f.mask,"",f.name,
                        eigrpAdvertises(d,f)?"C":"C-",0));
                table.put(d.id,t);}
            for(int iter=0;iter<32;iter++){boolean changed=false;
                for(Adj ad:adjs){
                    if(!table.containsKey(ad.a.id)||!table.containsKey(ad.b.id))continue;
                    if(!eigrpOnIface(ad.a,ad.aIf)||!eigrpOnIface(ad.b,ad.bIf))continue;
                    changed|=eigrpExchange(table,ad.a,ad.b,ad.aIf,ad.bIf);
                    changed|=eigrpExchange(table,ad.b,ad.a,ad.bIf,ad.aIf);}
                if(!changed)break;}
            HashMap<String,RouteEntry> mine=table.get(target.id);
            if(mine!=null)for(RouteEntry r:mine.values())if("D".equals(r.code))result.add(r);
        }
        return result;
    }
    boolean eigrpAdvertises(Device d,Iface f){
        for(String[] n:d.eigrpNets)if(Ip.wildcardMatch(f.ip,n[0],n[1]))return true;
        return false;}
    boolean eigrpExchange(HashMap<Integer,HashMap<String,RouteEntry>> table,Device from,Device to,Iface fromIf,Iface toIf){
        boolean changed=false;HashMap<String,RouteEntry> src=table.get(from.id),dst=table.get(to.id);
        if(src==null||dst==null)return false;
        for(RouteEntry r:new ArrayList<RouteEntry>(src.values())){
            if("C-".equals(r.code))continue;
            String key=r.net+"/"+r.mask;RouteEntry cur=dst.get(key);
            int nm=r.metric+2816;
            if(cur==null||("D".equals(cur.code)&&nm<cur.metric)){
                dst.put(key,new RouteEntry(r.net,r.mask,fromIf.ip,toIf.name,"D",nm));changed=true;}}
        return changed;}
    boolean ripExchange(HashMap<Integer,HashMap<String,RouteEntry>> table,Device from,Device to,Iface fromIf,Iface toIf){
        boolean changed=false;HashMap<String,RouteEntry> src=table.get(from.id),dst=table.get(to.id);
        if(src==null||dst==null)return false;
        for(RouteEntry r:new ArrayList<RouteEntry>(src.values())){
            if("C-".equals(r.code))continue;
            String key=r.net+"/"+r.mask;RouteEntry cur=dst.get(key);
            int nm=r.metric+1;if(nm>=16)continue;
            if(cur==null||("R".equals(cur.code)&&nm<cur.metric)){
                dst.put(key,new RouteEntry(r.net,r.mask,fromIf.ip,toIf.name,"R",nm));changed=true;}}
        return changed;
    }

    boolean aclPermit(Device d,String aclName,String srcIp,String dstIp){
        return aclPermit(d,aclName,srcIp,dstIp,"icmp",-1,false);}
    boolean aclPermit(Device d,String aclName,String srcIp,String dstIp,
                      String proto,int port,boolean established){
        if(aclName==null||aclName.length()==0)return true;
        ArrayList<AclRule> rules=d.acls.get(aclName);
        // Referenced but undefined/empty ACL fails closed: a typo in
        // access-group must not silently become permit-all.
        if(rules==null||rules.isEmpty())return false;
        ArrayList<AclRule> sorted=new ArrayList<AclRule>(rules);
        Collections.sort(sorted,new Comparator<AclRule>(){public int compare(AclRule x,AclRule y){return x.seq-y.seq;}});
        String pr=proto==null?"ip":proto.toLowerCase();
        for(AclRule r:sorted){
            if(!r.proto.equals("ip")&&!r.proto.equals(pr))continue;
            if(r.established&&!established)continue;
            if(r.port>=0){
                if(port<0)continue;
                boolean pok=r.portOp.equals("eq")?port==r.port
                    :r.portOp.equals("gt")?port>r.port
                    :r.portOp.equals("lt")?port<r.port
                    :r.portOp.equals("neq")?port!=r.port:false;
                if(!pok)continue;}
            boolean sOk=r.anySrc||Ip.wildcardMatch(srcIp,r.srcNet,r.srcWild);
            boolean dOk=r.anyDst||r.dstNet.length()==0||Ip.wildcardMatch(dstIp,r.dstNet,r.dstWild);
            try{int n=Integer.parseInt(aclName);if(n<100)dOk=true;}catch(Exception e){}
            if(sOk&&dOk)return r.permit;}
        return false; // implicit deny
    }

    SimResult ping(Device src,String dstIp){return ping(src,dstIp,null);}
    SimResult ping(Device src,String dstIp,String srcIpOverride){
        return pingInternal(src,dstIp,srcIpOverride,true);}
    // v2.9: ICMP needs the reply too — a one-way route must not
    // report success (self-check probe V7 caught this false green).
    SimResult pingInternal(Device src,String dstIp,String srcIpOverride,
                           boolean checkReturn){
        return pingInternal(src,dstIp,srcIpOverride,checkReturn,"icmp",-1,false);}
    SimResult pingInternal(Device src,String dstIp,String srcIpOverride,
                           boolean checkReturn,String proto,int port,
                           boolean established){
        SimResult res=new SimResult();
        if(!Ip.valid(dstIp))return res.fail("目标地址格式错误："+dstIp);
        if(dstIp.equals("255.255.255.255"))
            return res.fail("255.255.255.255 是受限广播地址，不能作为单播 ping 目标（广播不经路由器转发）");
        {Iface sf0=src.firstIpIface();
         if(sf0!=null&&sf0.hasIp()){long bc=Ip.parse(Ip.network(sf0.ip,sf0.mask))
                |(~Ip.parse(sf0.mask)&0xFFFFFFFFL);
            if(Ip.parse(dstIp)==bc&&Ip.prefixLen(sf0.mask)<31)
                return res.fail(dstIp+" 是本网段广播地址，不能作为单播 ping 目标");}}
        // own address only counts when that interface is really up
        for(Iface f:src.ifaces)if(f.hasIp()&&f.ip.equals(dstIp)){
            if(ifaceUpEff(src,f)||f.name.startsWith("Loopback")){
                res.ok=true;res.hops.add(src.name);res.reason="本机地址";
                res.reachedDestination=true;return res;}
            IfaceState st=ifaceState(src,f);
            return res.failAt(src.name+" 接口 "+f.name+" "+st.text()
                +"，本机地址 "+dstIp+" 当前不可用",src.name,f.name,st.reason);}
        String srcIp=srcIpOverride;
        Iface srcIf=null;
        if(srcIp!=null){for(Iface f:src.ifaces)if(f.hasIp()&&f.ip.equals(srcIp))srcIf=f;}
        if(srcIf==null){
            // choose iface toward dst if router, else first ip iface
            if(src.canRoute()){RouteEntry r=lookup(src,dstIp);
                if(r!=null)srcIf=src.iface(r.iface);}
            if(srcIf==null)for(Iface f:src.ifaces)
                if(f.hasIp()&&ifaceUpEff(src,f)&&Ip.inSubnet(dstIp,f.ip,f.mask)){srcIf=f;break;}
            if(srcIf==null)srcIf=src.firstIpIface();
            if(srcIf==null)for(Iface f:src.ifaces)
                if(f.hasIp()){srcIf=f;break;}
            if(srcIf!=null)srcIp=srcIf.ip;}
        if(srcIf==null){ // D4: configured but shutdown != no IP
            for(Iface f:src.ifaces)if(f.hasIp()&&!f.up)
                return res.fail(src.name+" 接口 "+f.name+" 未开启（shutdown，需 no shutdown）");}
        if(srcIf==null||srcIp==null||srcIp.length()==0)
            return res.fail(src.name+" 没有配置 IP 地址（先在 IP 配置或 CLI 中设置）");
        if(!ifaceUpEff(src,srcIf)){IfaceState st=ifaceState(src,srcIf);
            return res.failAt(src.name+" 接口 "+srcIf.name+" "+st.text()
                +"，报文无法从源接口发出",src.name,srcIf.name,st.reason);}
        Device cur=src;Iface ingress=null;String curSrc=srcIp;int hopsLeft=16;
        res.hops.add(src.name);
        while(hopsLeft-->0){
            // decide egress + next hop ip at cur
            String nextHopIp=null;Iface egress=null;String routeCode="";
            if(cur.isEnd()||(cur.type==DevType.SWITCH&&!cur.canRoute())){
                Iface f=null;
                for(Iface ff:cur.ifaces)if(ff.hasIp()&&ifaceUpEff(cur,ff)
                    &&Ip.inSubnet(dstIp,ff.ip,ff.mask)){f=ff;break;}
                if(f==null)f=cur.firstIpIface();if(f==null)return res.fail(cur.name+" 没有 IP 地址");
                RouteCfg sr=null;int srLen=-1;
                for(RouteCfg rc:cur.staticRoutes)
                    if(Ip.inSubnet(dstIp,rc.net,rc.mask)
                        &&Ip.prefixLen(rc.mask)>srLen){
                        sr=rc;srLen=Ip.prefixLen(rc.mask);}
                if(Ip.inSubnet(dstIp,f.ip,f.mask)){nextHopIp=dstIp;egress=f;}
                else if(sr!=null&&Ip.valid(sr.nextHop)){nextHopIp=sr.nextHop;egress=f;
                    if(!Ip.inSubnet(sr.nextHop,f.ip,f.mask))
                        return res.fail("静态路由下一跳 "+sr.nextHop+" 与本机 IP 不在同一网段");}
                else if(cur.gateway.length()>0&&Ip.valid(cur.gateway)){nextHopIp=cur.gateway;egress=f;
                    if(!Ip.inSubnet(cur.gateway,f.ip,f.mask))
                        return res.fail("默认网关 "+cur.gateway+" 与本机 IP 不在同一网段，无法到达网关");}
                else if(f.ip.startsWith("169.254."))
                    return res.fail(cur.name+" 本机 IPv4 为 APIPA 自动专用地址 "+f.ip+"/"+Ip.prefixLen(f.mask)
                        +"（DHCP 获取失败），与目标 "+dstIp+" 不同网段且无默认网关；先修 DHCP/手动配同网段 IP，不要只改网关");
                else return res.fail(cur.name+" 未配置默认网关，目标 "+dstIp+" 与本机 "+f.ip+"/"+Ip.prefixLen(f.mask)+" 不在本网段，无路可走");
            } else if(cur.canRoute()){
                if(cur.type==DevType.ASA&&ingress!=null){
                    // ASA: lower security cannot initiate to higher without ACL
                    Iface eg0=null;RouteEntry rr=lookup(cur,dstIp);
                    if(rr!=null)eg0=cur.iface(rr.iface);
                    if(eg0!=null&&ingress.securityLevel>=0&&eg0.securityLevel>ingress.securityLevel
                        &&ingress.aclIn.length()==0)
                        return res.fail("ASA 安全级别拦截："+ingress.nameif+"("+ingress.securityLevel
                            +") -> "+eg0.nameif+"("+eg0.securityLevel+") 低到高默认拒绝，需在 "+ingress.name+" 入方向配 ACL 放行");}
                RouteEntry r=lookup(cur,dstIp);
                if(r==null){
                    RouteCfg bestCfg=null;int bestLen=-1;
                    for(RouteCfg sc:cur.staticRoutes)
                        if(Ip.inSubnet(dstIp,sc.net,sc.mask)
                            &&Ip.prefixLen(sc.mask)>bestLen){
                            bestCfg=sc;bestLen=Ip.prefixLen(sc.mask);}
                    if(bestCfg!=null){
                        StaticState st=staticRouteState(cur,bestCfg);
                        if(!st.installed)
                            return res.failAt(cur.name+" 静态路由 "
                                +bestCfg.net+"/"+bestLen+" 未装表："+st.detail
                                +"，报文在此无路由",cur.name,st.exit,st.code);
                        if(st.code.equals("next-hop-missing"))
                            return res.failAt(cur.name+" 的下一跳 "
                                +bestCfg.nextHop+" 不存在（没有设备配置该地址；"
                                +"检查静态路由下一跳，不是目标 "+dstIp+" 的问题）",
                                cur.name,st.exit,st.code);}
                    return res.failAt(cur.name+" 没有到达 "+dstIp
                        +" 的路由（无路由：检查静态路由/RIP/OSPF 配置）",
                        cur.name,"","no-route");}
                egress=cur.iface(r.iface);
                if(egress==null)return res.fail(cur.name+" 路由出口接口不存在");
                if(!egress.up)return res.fail(cur.name+" 接口 "+egress.name+" 未开启（shutdown，需 no shutdown）");
                if(r.code.equals("S")&&r.nextHop.length()==0&&egress.hasIp()
                        &&!egress.name.startsWith("Serial")
                        &&!Ip.inSubnet(dstIp,egress.ip,egress.mask))
                    return res.fail(cur.name+" 静态路由出口接口选错：出口 "+egress.name
                        +"（"+egress.ip+"/"+Ip.prefixLen(egress.mask)+"）不在目标 "+dstIp
                        +" 所在网段，出口型静态路由会直接在该口 ARP 目标而无人应答；"
                        +"这不是普通二层故障，改用朝向目标网段的出口接口，或改写为下一跳型 ip route <网段> <掩码> <下一跳IP>");
                routeCode=r.code;
                nextHopIp=r.nextHop.length()>0?r.nextHop:dstIp;
                // ACL in on ingress
                if(ingress!=null&&ingress.aclIn.length()>0&&!aclPermit(cur,ingress.aclIn,curSrc,dstIp,proto,port,established))
                    return res.fail("ACL 拦截："+cur.name+" 接口 "+ingress.name+" 入方向 ACL "+ingress.aclIn+" 拒绝了 "+curSrc+" -> "+dstIp);
                if(egress.aclOut.length()>0&&!aclPermit(cur,egress.aclOut,curSrc,dstIp,proto,port,established))
                    return res.fail("ACL 拦截："+cur.name+" 接口 "+egress.name+" 出方向 ACL "+egress.aclOut+" 拒绝了 "+curSrc+" -> "+dstIp);
                // NAT inside->outside
                if(ingress!=null&&"inside".equals(ingress.natRole)&&"outside".equals(egress.natRole)){
                    String translated=null;
                    for(NatCfg n:cur.natCfgs){
                        if(n.insideLocal.length()>0&&n.insideLocal.equals(curSrc)){translated=n.insideGlobal;break;}
                        if(n.acl.length()>0&&aclPermit(cur,n.acl,curSrc,dstIp)){
                            translated=n.poolStart.length()>0?n.poolStart:egress.ip;break;}}
                    if(translated!=null){res.natInfo="NAT 转换："+curSrc+" -> "+translated+"（"+cur.name+"）";curSrc=translated;}
                }
            } else return res.fail(cur.name+" 不能转发 IP 报文");
            // L2 deliver to nextHopIp owner
            if(!nextHopIp.equals(dstIp)&&deviceByIp(nextHopIp)==null)
                return res.failAt(cur.name+" 的下一跳 "+nextHopIp
                    +" 不存在（没有设备配置该地址；检查静态路由/默认网关的下一跳，不是目标 "
                    +dstIp+" 的问题）",cur.name,egress==null?"":egress.name,
                    "next-hop-missing");
            String[] fr=new String[1];
            L2Hit hit=l2Reach(cur,egress,nextHopIp,fr);
            if(hit==null){
                if(!cur.isEnd()&&nextHopIp.equals(dstIp)&&egress!=null
                        &&egress.hasIp()&&Ip.inSubnet(dstIp,egress.ip,egress.mask)){
                    String kind=routeCode.equals("C")?"直连出口接口"
                        :routeCode.equals("S")?"静态路由出口接口"
                        :routeCode.length()>0?"动态路由出口接口（"+routeCode+"）"
                        :"出口接口";
                    return res.failAt(cur.name+" "+kind+" "+egress.name
                        +" 二层达不到目标 "+dstIp+"："+fr[0]
                        +"（先核对出口接口是否朝向目标网段/连线对端，而不是泛查二层）",
                        cur.name,egress.name,"l2-unreachable");}
                if(cur.isEnd()&&nextHopIp.equals(cur.gateway))
                    return res.failAt("到达不了默认网关 "+nextHopIp+"："+fr[0],
                        cur.name,egress==null?"":egress.name,"gateway-unreachable");
                return res.failAt(fr[0],cur.name,
                    egress==null?"":egress.name,"l2-unreachable");}
            for(String h:hit.path)if(!res.hops.get(res.hops.size()-1).equals(h))res.hops.add(h);
            if(nextHopIp.equals(dstIp)){
                res.reachedDestination=true;
                if(checkReturn&&hit.dev!=src){
                    SimResult back=pingInternal(hit.dev,curSrc,dstIp,false,proto,-1,true);
                    if(!back.ok){res.direction="return";
                        return res.failAt("去程通但回程不通："
                            +back.reason+"（检查回程路由/默认网关）",
                            back.faultDevice,back.faultIface,
                            back.faultCode.length()>0?back.faultCode:"return-path");}}
                res.ok=true;res.reason="连通";return res;}
            // move to next hop device (must be router-like to forward)
            if(!hit.dev.canRoute()){
                if(hit.dev.type==DevType.SWITCH&&hit.dev.isL3Switch()&&!hit.dev.ipRouting)
                    return res.fail("下一跳 "+nextHopIp+" 在三层交换机 "+hit.dev.name+" 上，但未启用 ip routing，不能跨 VLAN 转发");
                if(hit.dev.type==DevType.SWITCH)
                    return res.fail("下一跳 "+nextHopIp+" 在二层交换机 "+hit.dev.name+" 上（"+hit.dev.model()+"），二层交换机不能转发 IP 报文");
                return res.fail("下一跳 "+nextHopIp+" 在 "+hit.dev.name+" 上，但它不是路由器，不能转发");}
            if(hit.dev==cur)return res.fail("路由环路：报文回到 "+cur.name);
            ingress=hit.iface;cur=hit.dev;
        }
        return res.fail("跳数超过上限（可能存在路由环路）");
    }

    SimResult traceroute(Device src,String dstIp){
        // reuse ping path; hops from ping result
        return ping(src,dstIp);
    }

    // DHCP: returns message; mutates pc + bindings
    String dhcpRequest(Device pc){
        Iface f=pc.type==DevType.LAPTOP&&pc.wifiSsid.length()>0
            ?pc.iface("Wireless0"):pc.iface("FastEthernet0");
        if(f==null)f=pc.firstIpIface();
        if(f==null)return "DHCP 失败：设备没有可用接口";
        if(!f.up)return failDhcp(pc,f,"DHCP 失败：接口 "+f.name
            +" 已 shutdown，先 no shutdown 再获取（检查不会擅自开启接口）");
        // Candidates must be in the same L2 broadcast domain:
        // proven by l2Reach to an IP the device owns (checks cable,
        // shutdown and VLAN). Direct-link/switch expansion without
        // that proof let DHCP succeed across VLANs/down links.
        LinkedHashSet<Device> cand=new LinkedHashSet<Device>();
        for(Device d:p.devices)if(d!=pc)for(Iface di:d.ifaces)if(di.hasIp()){
            String[] fr=new String[1];if(l2Reach(pc,f,di.ip,fr)!=null){cand.add(d);break;}}
        // DHCP relay: router iface with ip helper-address forwards the
        // broadcast to the named server (pool must serve this subnet).
        for(Device relay:cand)for(Iface rf:relay.ifaces){
            if(rf.helperAddress.length()==0||!rf.hasIp())continue;
            String[] fr2=new String[1];
            if(l2Reach(pc,f,rf.ip,fr2)==null)continue;
            Device srv=deviceByIp(rf.helperAddress);
            if(srv==null)continue;
            for(DhcpPool pool:srv.dhcpPools.values()){
                if(!pool.enabled||pool.net.length()==0)continue;
                if(!Ip.inSubnet(rf.ip,pool.net,pool.mask))continue;
                String ip=allocIp(srv,pool.net,pool.mask);
                if(ip==null)return failDhcp(pc,f,srv.name+" DHCP 地址池已耗尽");
                applyDhcp(pc,f,ip,pool.mask,pool.gateway,pool.dns);
                srv.dhcpBindings.put(pc.name+" ("+pc.mac()+")",ip);
                return "经 "+relay.name+" 中继（helper-address "+rf.helperAddress
                    +"）从 "+srv.name+" 获取成功：IP "+ip+" / "+pool.mask
                    +"，网关 "+pool.gateway+"，DNS "+pool.dns;}
            if(srv.type==DevType.SERVER&&srv.dhcpServerOn&&srv.dhcpStart.length()>0){
                String ip=allocServerDhcp(srv);
                if(ip==null)return failDhcp(pc,f,srv.name+" DHCP 地址池已耗尽");
                applyDhcp(pc,f,ip,srv.dhcpMask,srv.dhcpGateway,srv.dhcpDns);
                srv.dhcpBindings.put(pc.name+" ("+pc.mac()+")",ip);
                return "经 "+relay.name+" 中继（helper-address "+rf.helperAddress
                    +"）从 "+srv.name+" 获取成功：IP "+ip+" / "+srv.dhcpMask
                    +"，网关 "+srv.dhcpGateway+"，DNS "+srv.dhcpDns;}
        }
        for(Device srv:cand){
            // router/wireless pool
            for(DhcpPool pool:srv.dhcpPools.values()){
                if(!pool.enabled||pool.net.length()==0)continue;
                if(srv.type==DevType.WIRELESS&&!srv.wifiDhcp)continue;
                // pool must match a srv iface subnet reachable... require srv iface in pool net
                boolean match=false;for(Iface si:srv.ifaces)if(si.hasIp()&&Ip.inSubnet(si.ip,pool.net,pool.mask))match=true;
                if(!match)continue;
                String ip=allocIp(srv,pool.net,pool.mask);
                if(ip==null)return failDhcp(pc,f,srv.name+" DHCP 地址池已耗尽");
                applyDhcp(pc,f,ip,pool.mask,pool.gateway,pool.dns);
                srv.dhcpBindings.put(pc.name+" ("+pc.mac()+")",ip);
                return "从 "+srv.name+" 获取成功：IP "+ip+" / "+pool.mask+"，网关 "+pool.gateway+"，DNS "+pool.dns;
            }
            // server DHCP service
            if(srv.type==DevType.SERVER&&srv.dhcpServerOn&&srv.dhcpStart.length()>0){
                String ip=allocServerDhcp(srv);
                if(ip==null)return failDhcp(pc,f,srv.name+" DHCP 地址池已耗尽");
                applyDhcp(pc,f,ip,srv.dhcpMask,srv.dhcpGateway,srv.dhcpDns);
                srv.dhcpBindings.put(pc.name+" ("+pc.mac()+")",ip);
                return "从 "+srv.name+" 获取成功：IP "+ip+" / "+srv.dhcpMask+"，网关 "+srv.dhcpGateway+"，DNS "+srv.dhcpDns;
            }
        }
        return failDhcp(pc,f,"DHCP 失败：局域网内没有可用的 DHCP 服务器（检查服务器/路由器 DHCP 配置与连线）");
    }
    // D-2: DHCP failure is explicit: mode=dhcp, APIPA address,
    // gateway/DNS cleared. The old static address is never kept
    // silently under a dhcp mode label.
    String failDhcp(Device pc,Iface f,String why){
        pc.pcMode="dhcp";pc.gateway="";pc.dns="";
        if(f!=null){f.ip="169.254."+(pc.id%250+2)+"."+(pc.id*7%250+2);
            f.mask="255.255.0.0";} // never silently un-shutdown
        return why+"；未获得地址，已使用自动专用地址 APIPA "
            +(f!=null?f.ip:"")+"/16（原静态地址已失效，修好 DHCP 后重新获取）";}
    void applyDhcp(Device pc,Iface f,String ip,String mask,String gw,String dns){
        f.ip=ip;f.mask=mask;pc.gateway=gw;pc.dns=dns;pc.pcMode="dhcp";}
    boolean ipUsed(String ip){for(Device d:p.devices)for(Iface f:d.ifaces)if(ip.equals(f.ip))return true;
        for(Device d:p.devices)if(d.dhcpBindings.containsValue(ip))return true;return false;}
    boolean excluded(Device srv,String ip){for(String[] e:srv.dhcpExcluded){
        long v=Ip.parse(ip),a=Ip.parse(e[0]),b=Ip.parse(e[1]);if(v>=a&&v<=b)return true;}return false;}
    String allocIp(Device srv,String net,String mask){
        long base=Ip.parse(net),m=Ip.parse(mask);long hostBits=(~m)&0xFFFFFFFFL;
        for(long h=2;h<hostBits;h++){String ip=Ip.fmt(base+h);
            if(!ipUsed(ip)&&!excluded(srv,ip))return ip;}
        return null;}
    String allocServerDhcp(Device srv){
        String start=srv.dhcpStart,end=srv.dhcpEnd;
        if(start.contains("-")){String[] parts=start.split("-",2);
            start=parts[0].trim();end=parts[1].trim();
            if(end.matches("\\d{1,3}")&&Ip.valid(start))
                end=start.substring(0,start.lastIndexOf('.')+1)+end;
            srv.dhcpStart=start;srv.dhcpEnd=end;}
        if(!Ip.valid(start))return null;
        if(!Ip.valid(end)){
            long a=Ip.parse(start);
            end=Ip.fmt(Math.min((a&0xFFFFFF00L)|254,a+50));srv.dhcpEnd=end;}
        if(srv.dhcpMask.length()==0||!Ip.valid(srv.dhcpMask))srv.dhcpMask="255.255.255.0";
        return allocRange(srv,start,end);}
    String allocRange(Device srv,String start,String end){
        long a=Ip.parse(start),b=Ip.parse(end);if(a<0||b<a)return null;
        long lim=Math.min(b,a+65535); // cap scan: pool larger than /16 is a config error
        for(long v=a;v<=lim;v++){String ip=Ip.fmt(v);if(!ipUsed(ip)&&!excluded(srv,ip))return ip;}
        return null;}

    // DNS + Web
    static class WebResult{boolean ok;String text="",reason="",resolvedIp="",steps="";}
    WebResult fetchWeb(Device pc,String host){
        WebResult r=new WebResult();StringBuilder steps=new StringBuilder();
        String ip=host;
        if(!Ip.valid(host)){
            if(pc.dns.length()==0){r.reason="未配置 DNS 服务器地址，无法解析域名 "+host;return r;}
            steps.append("1) 向 DNS 服务器 ").append(pc.dns).append(" 查询 ").append(host).append("（UDP 53）\n");
            SimResult pr=ping(pc,pc.dns);
            if(!pr.ok){r.reason="DNS 服务器不可达："+pr.reason;r.steps=steps.toString();return r;}
            Device dnsSrv=null;for(Device d:p.devices)for(Iface f:d.ifaces)if(f.ip.equals(pc.dns))dnsSrv=d;
            if(dnsSrv==null||dnsSrv.type!=DevType.SERVER||!dnsSrv.dnsOn){
                r.reason=pc.dns+" 上没有开启 DNS 服务";r.steps=steps.toString();return r;}
            String rec=dnsSrv.dnsRecords.get(host.toLowerCase());
            if(rec==null){r.reason="DNS 解析失败："+dnsSrv.name+" 没有 "+host+" 的记录";r.steps=steps.toString();return r;}
            ip=rec;steps.append("2) 解析结果：").append(host).append(" -> ").append(ip).append("\n");
        }
        r.resolvedIp=ip;
        steps.append("3) 与 Web 服务器 ").append(ip).append(" 建立 TCP 连接（端口 80，三次握手 SYN / SYN+ACK / ACK）\n");
        SimResult pr=ping(pc,ip);
        if(!pr.ok){r.reason="Web 服务器不可达："+pr.reason;r.steps=steps.toString();return r;}
        Device web=null;for(Device d:p.devices)for(Iface f:d.ifaces)if(f.ip.equals(ip))web=d;
        if(web==null||web.type!=DevType.SERVER||!web.httpOn){
            r.reason=ip+" 上没有开启 Web（HTTP）服务";r.steps=steps.toString();return r;}
        steps.append("4) 发送 HTTP GET /，收到 200 OK\n");
        r.ok=true;r.text=web.httpText;r.steps=steps.toString();return r;
    }



    // ---- v1.6 services: mail / FTP / TFTP / AAA / traffic (real reachability) ----
    Device deviceByIp(String ip){for(Device d:p.devices)for(Iface f:d.ifaces)
        if(f.hasIp()&&f.ip.equals(ip))return d;return null;}
    String resolveHost(Device pc,String host){
        if(Ip.valid(host))return host;
        // No device-name shortcut: names resolve only via the
        // configured DNS server + records (or use the IP directly).
        if(pc.dns.length()==0)return "";
        Device dnsSrv=deviceByIp(pc.dns);
        if(dnsSrv==null||dnsSrv.type!=DevType.SERVER||!dnsSrv.dnsOn)return "";
        if(!ping(pc,pc.dns).ok)return "";
        String rec=dnsSrv.dnsRecords.get(host.toLowerCase());
        return rec==null?"":rec;}
    // returns null on success path check, else failure reason
    String serviceGate(Device pc,String host,String svcName,boolean on){
        String ip=resolveHost(pc,host);
        if(ip.length()==0)return "无法解析 "+host+"（检查 DNS 配置与记录）";
        SimResult r=ping(pc,ip);
        if(!r.ok)return "服务器不可达："+r.reason;
        Device srv=deviceByIp(ip);
        if(srv==null||srv.type!=DevType.SERVER)return ip+" 不是服务器，没有"+svcName+"服务";
        if(!on)return srv.name+" 的"+svcName+"服务未开启（去服务器「服务配置」打开）";
        return null;}
    Device serverAt(Device pc,String host){return deviceByIp(resolveHost(pc,host));}
    String sendMail(Device pc,String serverHost,String to,String subject,String body){
        String ip=resolveHost(pc,serverHost);
        Device srv=ip.length()>0?deviceByIp(ip):null;
        String gate=serviceGate(pc,serverHost,"邮件（SMTP 25）",srv!=null&&srv.mailOn);
        if(gate!=null)return gate;
        if(to==null||!to.contains("@")||to.startsWith("@")||to.endsWith("@"))
            return "邮件发送失败：收件人格式应为 user@"+srv.mailDomain;
        String dom=to.substring(to.indexOf('@')+1);
        if(!dom.equalsIgnoreCase(srv.mailDomain))
            return "邮件发送失败：域名 "+dom+" 不是本邮件服务器的域 "
                +srv.mailDomain+"，无法投递";
        String from=pc.name.toLowerCase()+"@"+srv.mailDomain;
        // deliver to recipient device mailbox if it exists in topology, else server spool
        String user=to.contains("@")?to.substring(0,to.indexOf('@')):to;
        Device rcpt=null;
        for(Device d:p.devices)if(d.isEnd()&&d.name.equalsIgnoreCase(user))rcpt=d;
        String msg=from+"|"+subject.replace("|","｜")
            +"|"+body.replace("|","｜");
        if(rcpt!=null)rcpt.mailBox.add(msg);else srv.mailBox.add(msg);
        return "邮件已投递："+from+" -> "+to+"（经 "+srv.name+" SMTP 25"
            +(rcpt!=null?"，已送达 "+rcpt.name+" 收件箱":"，存入服务器邮箱")+"）";}
    ArrayList<String> fetchMail(Device pc,String serverHost){
        ArrayList<String> out=new ArrayList<String>();
        String ip=resolveHost(pc,serverHost);
        Device srv=ip.length()>0?deviceByIp(ip):null;
        String gate=serviceGate(pc,serverHost,"邮件（POP3 110）",srv!=null&&srv.mailOn);
        if(gate!=null){out.add("ERR|"+gate);return out;}
        out.addAll(pc.mailBox);
        return out;}
    String ftpList(Device pc,String host){
        String ip=resolveHost(pc,host);Device srv=ip.length()>0?deviceByIp(ip):null;
        String gate=serviceGate(pc,host,"FTP（21）",srv!=null&&srv.ftpOn);
        if(gate!=null)return "ERR:"+gate;
        StringBuilder b=new StringBuilder("已连接 "+srv.name+" ("+ip+") FTP\n");
        if(srv.ftpFiles.isEmpty())b.append("（目录为空）");
        for(Map.Entry<String,String> e:srv.ftpFiles.entrySet())
            b.append("-rw-r--r--  ").append(e.getValue().length()).append("  ").append(e.getKey()).append("\n");
        return b.toString().trim();}
    String ftpPut(Device pc,String host,String name,String content){
        String ip=resolveHost(pc,host);Device srv=ip.length()>0?deviceByIp(ip):null;
        String gate=serviceGate(pc,host,"FTP（21）",srv!=null&&srv.ftpOn);
        if(gate!=null)return gate;
        if(name==null||name.trim().length()==0)return "上传失败：文件名不能为空";
        srv.ftpFiles.put(name,content);
        return "上传成功："+name+"（"+content.length()+" 字节）-> "+srv.name;}
    String ftpGet(Device pc,String host,String name){
        String ip=resolveHost(pc,host);Device srv=ip.length()>0?deviceByIp(ip):null;
        String gate=serviceGate(pc,host,"FTP（21）",srv!=null&&srv.ftpOn);
        if(gate!=null)return "ERR:"+gate;
        String c=srv.ftpFiles.get(name);
        if(c==null)return "ERR:服务器上没有文件 "+name;
        pc.textFiles.put(name,c);
        return "下载成功："+name+" 已保存到本机文件\n----\n"+c;}
    String tftpTransfer(Device pc,String host,String name,boolean upload,String content){
        String ip=resolveHost(pc,host);Device srv=ip.length()>0?deviceByIp(ip):null;
        String gate=serviceGate(pc,host,"TFTP（UDP 69）",srv!=null&&srv.tftpOn);
        if(gate!=null)return gate;
        if(upload){if(name==null||name.trim().length()==0)
                return "TFTP 上传失败：文件名不能为空";
            srv.ftpFiles.put(name,content);
            return "TFTP 上传成功："+name+" -> "+srv.name;}
        String c=srv.ftpFiles.get(name);
        if(c==null)return "TFTP 失败：服务器上没有文件 "+name;
        pc.textFiles.put(name,c);
        return "TFTP 下载成功："+name+" 已保存到本机文件";}
    String aaaAuth(Device pc,String host,String user,String pass){
        String ip=resolveHost(pc,host);Device srv=ip.length()>0?deviceByIp(ip):null;
        String gate=serviceGate(pc,host,"AAA（RADIUS 1812）",srv!=null&&srv.aaaOn);
        if(gate!=null)return gate;
        if(srv.aaaUser.equals(user)&&srv.aaaPass.equals(pass))
            return "AAA 认证成功：用户 "+user+" 通过 "+srv.name+" RADIUS 认证（Access-Accept）";
        return "AAA 认证失败：用户名或密码错误（Access-Reject）";}
    String trafficGen(Device pc,String dstHost,String proto,int port,int count){
        if(count<1||count>100)return "流量生成失败：数量应为 1-100，收到 "+count;
        if(proto==null||!(proto.equalsIgnoreCase("ICMP")
                ||proto.equalsIgnoreCase("TCP")||proto.equalsIgnoreCase("UDP")))
            return "流量生成失败：协议应为 ICMP/TCP/UDP";
        proto=proto.toUpperCase();
        String ip=resolveHost(pc,dstHost);
        if(ip.length()==0)return "无法解析目标 "+dstHost;
        Device dst=deviceByIp(ip);
        int ok=0;String last="";
        for(int i=0;i<count;i++){
            SimResult r=dst!=null?complexPdu(pc,dst,proto,port):ping(pc,ip);
            if(r.ok)ok++;last=r.reason;}
        return "流量生成完成："+proto+(port>0?" "+port:"")+" -> "+dstHost+" ("+ip+")\n"
            +"发送 "+count+"，成功 "+ok+"，失败 "+(count-ok)+"\n"+last;}
    ArrayList<Device> wifiScan(){ArrayList<Device> out=new ArrayList<Device>();
        for(Device d:p.devices)if(d.type==DevType.WIRELESS||d.type==DevType.AP)out.add(d);return out;}
    String wifiConnect(Device pc,Device ap){
        pc.wifiSsid=ap.ssid;pc.wifiPassword=ap.wifiPassword;
        String msg="已关联无线网络 "+ap.ssid+"（"+ap.name+"，信道 "+ap.wifiChannel
            +"，加密 "+ap.wifiSecurity+"）";
        if(ap.type==DevType.AP){
            msg+="\nAP 为二层桥接：笔记本 Wireless0 与 AP 以太口同网段，需手动配 IP 或由上行 DHCP 分配";
            return msg;}
        Iface lan=ap.iface("LAN");
        if(ap.wifiDhcp){String dhcp=dhcpRequest(pc);msg+="\n"+dhcp;}
        else if(lan!=null)msg+="\n手动配置 IP：网关 "+lan.ip;
        return msg;}

    // Inspect tool (PT Inspect): real summary of device state from the engine
    String inspectText(Device d){
        StringBuilder b=new StringBuilder();
        b.append(d.name).append("  MAC ").append(d.mac()).append("\n");
        if(d.isEnd())b.append("网关 ").append(d.gateway.length()>0?d.gateway:"未配置")
            .append("   DNS ").append(d.dns.length()>0?d.dns:"未配置")
            .append("   方式 ").append("dhcp".equals(d.pcMode)?"DHCP":"静态").append("\n");
        if(d.type==DevType.WIRELESS||d.type==DevType.AP)b.append("SSID ").append(d.ssid)
            .append("   信道 ").append(d.wifiChannel).append("   加密 ").append(d.wifiSecurity)
            .append("   DHCP ").append(d.wifiDhcp?"开":"关").append("\n");
        if(d.type==DevType.SERVER)b.append("Web ").append(d.httpOn?"开":"关")
            .append("   DNS服务 ").append(d.dnsOn?"开":"关")
            .append("   DHCP服务 ").append(d.dhcpServerOn?"开":"关")
            .append("\n邮件 ").append(d.mailOn?"开":"关").append("   FTP ").append(d.ftpOn?"开":"关")
            .append("   TFTP ").append(d.tftpOn?"开":"关").append("   AAA ").append(d.aaaOn?"开":"关").append("\n");
        b.append("\n-- 接口 --\n");
        for(Iface f:d.ifaces){
            Link l=p.linkOf(d.id,f.parent.length()>0?f.parent:f.name);
            IfaceState ist=ifaceState(d,f);
            b.append(f.name).append("  ").append(ist.text());
            if(f.hasIp())b.append("  ").append(f.ip).append("/").append(Ip.prefixLen(f.mask));
            if(f.dot1q>0)b.append("  dot1Q ").append(f.dot1q);
            if(l!=null){int oid=l.aDev==d.id?l.bDev:l.aDev;Device od=p.dev(oid);
                b.append("  -> ").append(od!=null?od.name:"?").append(linkUp(l)?" (连通)":" (未连通)");}
            b.append("\n");
        }
        if(d.isRouterLike()||d.type==DevType.SWITCH){
            b.append("\n-- 路由表 --\n");
            ArrayList<RouteEntry> rs=routes(d);
            if(rs.isEmpty())b.append("（无已装表路由，先配置接口 IP 并 no shutdown）\n");
            for(RouteCfg rc:d.staticRoutes){
                StaticState sst=staticRouteState(d,rc);
                if(!sst.installed)b.append("S  ").append(rc.net).append("/")
                    .append(Ip.prefixLen(rc.mask))
                    .append(" inactive（未装表：").append(sst.detail).append("）\n");}
            for(RouteEntry r:rs)b.append(r.code).append("  ").append(r.net).append("/").append(Ip.prefixLen(r.mask))
                .append(r.nextHop.length()>0?" via "+r.nextHop:" 直连")
                .append("  ").append(r.iface).append("\n");
            if(d.ripOn)b.append("RIP 已启用，宣告网段 ").append(d.ripNets).append("\n");
            if(d.ospfOn)b.append("OSPF 进程 ").append(d.ospfPid).append(" 已启用\n");
            if(!d.dhcpPools.isEmpty())b.append("DHCP 地址池 ").append(d.dhcpPools.keySet()).append("\n");
            if(!d.dhcpBindings.isEmpty())b.append("DHCP 已分配 ").append(d.dhcpBindings).append("\n");
        }
        if(d.type==DevType.SWITCH){
            b.append("\n-- VLAN --\n");
            for(Map.Entry<Integer,String> e:d.vlans.entrySet())
                b.append("VLAN ").append(e.getKey()).append("  ").append(e.getValue()).append("\n");
            b.append("\n-- MAC 地址表 --\n");
            ArrayList<String[]> macs=macTable(d);
            if(macs.isEmpty())b.append("（暂无学习到的 MAC）\n");
            for(String[] r:macs)b.append("VLAN").append(r[0]).append("  ").append(r[1])
                .append("  ").append(r[3]).append("\n");
        }
        ArrayList<String[]> arp=arpTable(d);
        if(!arp.isEmpty()){b.append("\n-- ARP 表 --\n");
            for(String[] r:arp)b.append(r[0]).append("  ").append(r[1]).append("  ").append(r[2]).append("\n");}
        return b.toString().trim();
    }

    // Simple PDU (PT Add Simple PDU): ping from src device to dst device,
    // hop list comes from the real ping simulation, never faked.
    SimResult pdu(Device src,Device dst){
        SimResult res=new SimResult();
        if(dst==null)return res.fail("目标设备不存在");
        Iface f=dst.firstIpIface();
        if(f==null){res.hops.add(src.name);
            return res.fail(dst.name+" 没有配置 IP 地址，PDU 无目标地址（先给它配 IP 或 DHCP 获取）");}
        return ping(src,f.ip);
    }

    // Complex PDU (PT Add Complex PDU): protocol + port through the real
    // ping path, then an honest service check at the destination.
    SimResult complexPdu(Device src,Device dst,String proto,int port){
        if(proto!=null)proto=proto.toUpperCase();
        SimResult base;
        if(dst==null||dst.firstIpIface()==null)base=pdu(src,dst);
        else base=pingInternal(src,dst.firstIpIface().ip,null,true,
            proto==null?"icmp":proto.toLowerCase(),port,false);
        if(!base.ok)return base;
        if(proto==null||proto.equals("ICMP")){base.reason="ICMP Echo 成功";return base;}
        boolean open=false;String svc="";
        if(proto.equals("TCP")&&port==80){open=dst.type==DevType.SERVER&&dst.httpOn;svc="HTTP 服务";}
        else if(proto.equals("UDP")&&port==53){open=dst.type==DevType.SERVER&&dst.dnsOn;svc="DNS 服务";}
        else if(proto.equals("TCP")&&port==23){open=dst.isRouterLike()||dst.type==DevType.SWITCH;svc="Telnet 管理";}
        else if(proto.equals("TCP")&&(port==25||port==110)){open=dst.type==DevType.SERVER&&dst.mailOn;svc=port==25?"SMTP 邮件":"POP3 邮件";}
        else if(proto.equals("TCP")&&port==21){open=dst.type==DevType.SERVER&&dst.ftpOn;svc="FTP 服务";}
        else if(proto.equals("UDP")&&port==69){open=dst.type==DevType.SERVER&&dst.tftpOn;svc="TFTP 服务";}
        else if(proto.equals("UDP")&&port==1812){open=dst.type==DevType.SERVER&&dst.aaaOn;svc="AAA/RADIUS 服务";}
        else if(proto.equals("UDP")&&port==67){open=dst.dhcpServerOn
            ||(dst.type==DevType.WIRELESS&&dst.wifiDhcp)||!dst.dhcpPools.isEmpty();svc="DHCP 服务";}
        if(open){base.reason=proto+" "+port+"（"+svc+"）开放，报文到达 "+dst.name;return base;}
        SimResult r=new SimResult();r.hops=base.hops;r.natInfo=base.natInfo;
        r.reachedDestination=true;r.direction="service";
        return r.failAt("网络可达，但 "+dst.name+" 的 "+proto+" 端口 "+port
            +" 未开放（目标拒绝/无此服务）",dst.name,"","service-closed");
    }

    // Simulation Event List row (PT Simulation mode): real hop data.
    static class SimEvent{double time;String device,type,info,detail;
        SimEvent(double t,String d,String ty,String i,String de){time=t;device=d;type=ty;info=i;detail=de;}}
    // Build events for a PDU: ARP resolution then per-hop protocol events.
    ArrayList<SimEvent> eventsFor(Device src,Device dst,String proto,int port){
        ArrayList<SimEvent> out=new ArrayList<SimEvent>();
        if(src==null||dst==null)return out;
        if(proto==null||proto.length()==0)proto="ICMP";
        Iface sf=src.firstIpIface(),df=dst.firstIpIface();
        String srcIp=sf!=null?sf.ip:"未配置",dstIp=df!=null?df.ip:"未配置";
        SimResult r=proto.equals("ICMP")?pdu(src,dst):complexPdu(src,dst,proto,port);
        double t=0.000;
        // ARP for first hop (gateway or destination)
        String arpTarget=srcIp;
        if(sf!=null&&df!=null&&!Ip.inSubnet(dstIp,sf.ip,sf.mask)&&src.gateway.length()>0)arpTarget=src.gateway;
        else arpTarget=dstIp;
        Device arpOwner=null;
        for(Device d:p.devices)for(Iface f:d.ifaces)if(f.hasIp()&&f.ip.equals(arpTarget))arpOwner=d;
        boolean arpValid=sf!=null&&df!=null&&Ip.valid(srcIp)&&Ip.valid(dstIp)
            &&ifaceUpEff(src,sf)&&Ip.valid(arpTarget);
        if(arpValid){out.add(new SimEvent(t,src.name,"ARP",
            "Who has "+arpTarget+"? Tell "+srcIp,
            layerText(src,arpOwner!=null?arpOwner:dst,"ARP",0,srcIp,arpTarget,
                "ARP 请求：广播询问 "+arpTarget+" 的 MAC 地址")));
        t+=0.001;}
        if(arpValid&&arpOwner!=null&&r.hops.size()>1
                &&!"l2-unreachable".equals(r.faultCode)
                &&!"gateway-unreachable".equals(r.faultCode)){
            out.add(new SimEvent(t,arpOwner.name,"ARP",
                arpTarget+" is at "+arpOwner.mac(),
                layerText(arpOwner,src,"ARP",0,arpTarget,srcIp,
                    "ARP 应答：单播返回 MAC "+arpOwner.mac())));
            t+=0.001;
        }
        String type=proto.equals("ICMP")?"ICMP":proto;
        ArrayList<String> hops=r.hops.isEmpty()?new ArrayList<String>(Arrays.asList(src.name)):r.hops;
        for(int i=0;i<hops.size();i++){
            Device at=p.devByName(hops.get(i));if(at==null)at=src;
            Device next=i+1<hops.size()?p.devByName(hops.get(i+1)):dst;
            if(next==null)next=dst;
            boolean last=i==hops.size()-1;
            String info=last?(r.ok?dst.name+" 收到并应答"
                    :("return".equals(r.direction)?"回程中断：":"在此中断：")+r.reason)
                :(i==0?"发出 "+type+" 报文":"转发 "+type+" 报文");
            String evDev=last&&!r.ok&&r.faultDevice.length()>0
                ?r.faultDevice:at.name;
            out.add(new SimEvent(t,evDev,type,info,
                layerText(at,next,type,port,srcIp,dstIp,info)));
            t+=0.001;
        }
        if(proto.equals("UDP")&&port==53&&r.ok)
            out.add(new SimEvent(t,dst.name,"DNS","DNS 应答：域名解析成功",
                layerText(dst,src,"DNS",53,dstIp,srcIp,"应用层 DNS 应答（UDP 53）")));
        if(proto.equals("TCP")&&port==80&&r.ok)
            out.add(new SimEvent(t,dst.name,"HTTP","HTTP 200 OK，返回网页内容",
                layerText(dst,src,"HTTP",80,dstIp,srcIp,"应用层 HTTP 响应（TCP 80）")));
        if(proto.equals("UDP")&&port==67&&r.ok)
            out.add(new SimEvent(t,dst.name,"DHCP","DHCP Offer：下发地址配置",
                layerText(dst,src,"DHCP",67,dstIp,srcIp,"应用层 DHCP Offer（UDP 67）")));
        return out;
    }
    // OSI layer breakdown with real addresses (PT packet inspector style)
    String layerText(Device from,Device to,String proto,int port,String srcIp,String dstIp,String note){
        StringBuilder b=new StringBuilder();
        b.append(note).append("\n\n");
        b.append("物理层 Physical\n  介质：双绞线/光纤，信号已发送\n");
        b.append("数据链路层 Data Link (Ethernet II)\n");
        b.append("  源 MAC：").append(from!=null?from.mac():"-")
         .append("  目的 MAC：").append(to!=null?to.mac():"-").append("\n");
        b.append("  EtherType：").append("ARP".equals(proto)?"0x0806":"0x0800").append("\n");
        if(!"ARP".equals(proto)){
            b.append("网络层 Network (IPv4)\n");
            b.append("  源 IP：").append(srcIp).append("  目的 IP：").append(dstIp).append("\n");
            b.append("  TTL：64  协议号：").append("ICMP".equals(proto)?"1":("TCP".equals(proto)||"HTTP".equals(proto)?"6":"17")).append("\n");
            b.append("运输层 Transport\n");
            if("ICMP".equals(proto))b.append("  ICMP Echo 请求/应答（Type 8/0）\n");
            else b.append("  ").append("HTTP".equals(proto)?"TCP":("DNS".equals(proto)||"DHCP".equals(proto)?"UDP":proto))
                 .append(" 目的端口：").append(port>0?port:("-")).append("\n");
            b.append("应用层 Application\n  ");
            if("HTTP".equals(proto))b.append("HTTP GET / -> 200 OK");
            else if("DNS".equals(proto))b.append("DNS 查询/应答");
            else if("DHCP".equals(proto))b.append("DHCP Discover/Offer");
            else if("ICMP".equals(proto))b.append("Ping 连通性测试");
            else b.append(proto).append(" 报文");
            b.append("\n");
        } else {
            b.append("网络层：ARP 报文（不封装 IP）\n");
        }
        return b.toString().trim();
    }

    // MAC table for switch: learned from linked devices (through hubs/switches one level simplified: all L2 reachable end/router macs per port)
    ArrayList<String[]> macTable(Device sw){
        ArrayList<String[]> out=new ArrayList<String[]>();
        for(Iface f:sw.ifaces){if(f.name.startsWith("Vlan"))continue;
            Link l=p.linkOf(sw.id,f.name);if(l==null||!linkUp(l))continue;
            int otherId=l.aDev==sw.id?l.bDev:l.aDev;Device other=p.dev(otherId);if(other==null)continue;
            if(!"trunk".equals(f.swMode)&&!vlanExists(sw,f.accessVlan))continue;
            int vlan="trunk".equals(f.swMode)?0:f.accessVlan;
            if(other.type==DevType.SWITCH||other.type==DevType.HUB){
                // learn devices beyond, tagged with their access vlan if known
                for(Link l2:p.links){int oid=l2.aDev==other.id?l2.bDev:(l2.bDev==other.id?l2.aDev:-1);
                    if(oid<0||oid==sw.id)continue;Device od=p.dev(oid);if(od==null)continue;
                    String oIf=l2.aDev==other.id?l2.aIf:l2.bIf;Iface oi=other.iface(oIf);
                    int v=oi!=null&&other.type==DevType.SWITCH?oi.accessVlan:(vlan==0?1:vlan);
                    out.add(new String[]{""+v,od.mac(),"DYNAMIC",f.name});}
            } else out.add(new String[]{""+(vlan==0?1:vlan),other.mac(),"DYNAMIC",f.name});
        }
        return out;
    }
    ArrayList<String[]> arpTable(Device d){
        ArrayList<String[]> out=new ArrayList<String[]>();
        HashSet<String> seenIp=new HashSet<String>();
        for(Map.Entry<String,String> e:d.arpStatic.entrySet()){
            out.add(new String[]{e.getKey(),e.getValue(),"FastEthernet0"});seenIp.add(e.getKey());}
        for(Iface f:d.ifaces)if(f.hasIp()&&ifaceUpEff(d,f)){
            for(Device o:p.devices){if(o==d)continue;for(Iface oi:o.ifaces)if(oi.hasIp()&&Ip.inSubnet(oi.ip,f.ip,f.mask)){
                if(d.arpDeleted.contains(oi.ip)||seenIp.contains(oi.ip))continue;
                String[] fr=new String[1];
                if(l2Reach(d,f,oi.ip,fr)!=null){out.add(new String[]{oi.ip,o.mac(),f.name});seenIp.add(oi.ip);}}}}
        return out;
    }
}
