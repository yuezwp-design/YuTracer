package com.yuez.yutracer;
import java.util.*;

class Cli {
    Project p; Device d; Engine eng;
    String mode="user"; // user, priv, config, if, vlan, router-rip, router-ospf, router-eigrp, dhcp, acl, line
    Iface curIf=null; int curVlan=0; String curPool="",curAcl="";
    ArrayList<Iface> curIfs=new ArrayList<Iface>();
    boolean errGuard=false; String errGuardMsg="";
    boolean exited=false; // exit at user EXEC: UI closes terminal, no marker text
    ArrayList<String> history=new ArrayList<String>();
    String awaiting=""; // "" | enable | line (password prompt)
    Cli(Project p,Device d){this.p=p;this.d=d;eng=new Engine(p);}
    // D1: session state survives across run_cli calls (mode/interface)
    static class Session{String mode="user",curIf="",curPool="",curAcl="";
        int curVlan=0;ArrayList<String> curIfs=new ArrayList<String>();}
    Session saveSession(){Session ss=new Session();ss.mode=mode;
        ss.curIf=curIf==null?"":curIf.name;ss.curPool=curPool;ss.curAcl=curAcl;
        ss.curVlan=curVlan;for(Iface f:curIfs)ss.curIfs.add(f.name);return ss;}
    void restoreSession(Session ss){if(ss==null)return;
        mode=ss.mode;curPool=ss.curPool;curAcl=ss.curAcl;curVlan=ss.curVlan;
        curIf=ss.curIf.length()>0?d.iface(ss.curIf):null;
        curIfs.clear();for(String n:ss.curIfs){Iface f=d.iface(n);
            if(f!=null)curIfs.add(f);}
        if(mode.equals("if")&&curIf==null&&curIfs.isEmpty())mode="config";
        if(curIf==null&&!curIfs.isEmpty())curIf=curIfs.get(0);}
    String prompt(){
        String h=d.name;
        if(mode.equals("user"))return h+">";
        if(mode.equals("priv"))return h+"#";
        if(mode.equals("config"))return h+"(config)#";
        if(mode.equals("if"))return h+(curIfs.size()>1?"(config-if-range)#":"(config-if)#");
        if(mode.equals("vlan"))return h+"(config-vlan)#";
        if(mode.equals("router-rip")||mode.equals("router-ospf")||mode.equals("router-eigrp"))return h+"(config-router)#";
        if(mode.equals("line"))return h+"(config-line)#";
        if(mode.equals("dhcp"))return h+"(dhcp-config)#";
        if(mode.equals("acl"))return h+"(config-ext-nacl)#";
        return h+"#";
    }
    static String normIface(String s){
        String x=s.toLowerCase().replace(" ","");
        // g0/0, gi0/0, gigabitethernet0/0, fa0/1, f0/1, s0/0/0, vlan1, g0/0.10
        String[][] map={{"gigabitethernet","GigabitEthernet"},{"gi","GigabitEthernet"},{"g","GigabitEthernet"},
            {"fastethernet","FastEthernet"},{"fa","FastEthernet"},{"f","FastEthernet"},
            {"serial","Serial"},{"se","Serial"},{"s","Serial"},{"vlan","Vlan"},{"vl","Vlan"}};
        for(String[] m:map){if(x.startsWith(m[0])&&x.length()>m[0].length()&&Character.isDigit(x.charAt(m[0].length())))
            return m[1]+x.substring(m[0].length());}
        if(x.equals("lan"))return "LAN";if(x.equals("wan"))return "WAN";
        if(x.startsWith("dot11radio"))return "Dot11Radio"+x.substring(10);
        if(x.startsWith("wireless"))return "Wireless"+x.substring(8);
        if(x.startsWith("ethernet")&&x.length()>8&&Character.isDigit(x.charAt(8)))
            return "Ethernet"+x.substring(8);
        return s;
    }
    static boolean abbr(String tok,String full){if(tok.equals("cop")&&full.equals("copy"))return true;return tok.equals(full)||(tok.length()>=1&&full.startsWith(tok)&&full.length()-tok.length()>=2);}
    // IOS unique-prefix: expand tok against candidates; null = no match,
    // "!" = ambiguous (more than one candidate shares the prefix)
    static String expand(String tok,String... cands){
        String hit=null;
        for(String c:cands)if(c.startsWith(tok)){if(hit!=null&&!hit.equals(c))return "!";hit=c;}
        return hit;}
    static boolean abbr1(String tok,String full){return abbr(tok,full);}

    String[] commandsForMode(){
        if(mode.equals("user"))return new String[]{"enable","show","ping","traceroute","exit","?"};
        if(mode.equals("priv"))return new String[]{"configure terminal","show","ping","traceroute","disable","copy running-config startup-config","write memory","exit","?"};
        if(mode.equals("config")){
            if(d.type==DevType.SWITCH)return new String[]{"hostname","interface","interface range","vlan","ip default-gateway","access-list","ip access-list","enable secret","service password-encryption","line console 0","default interface","no","end","exit","show","do show","?"};
            return new String[]{"hostname","interface","interface range","vlan","ip route","router rip","router ospf","router eigrp","access-list","ip access-list","ip dhcp pool","ip dhcp excluded-address","ip nat inside source","enable secret","service password-encryption","line console 0","default interface","no","end","exit","show","do show","?"};}
        if(mode.equals("if")){
            if(d.type==DevType.SWITCH)return new String[]{"switchport mode access","switchport mode trunk","switchport access vlan","switchport trunk allowed vlan","switchport trunk native vlan","no switchport","ip address","description","duplex","speed","bandwidth","mtu","shutdown","no shutdown","exit","end","?"};
            return new String[]{"ip address","no shutdown","shutdown","encapsulation dot1Q","encapsulation ppp","clock rate","ip helper-address","standby","duplex","speed","bandwidth","mtu","ip nat inside","ip nat outside","ip access-group","description","no ip address","exit","end","?"};}
        if(mode.equals("vlan"))return new String[]{"name","exit","end","?"};
        if(mode.equals("router-rip"))return new String[]{"network","version 2","no auto-summary","exit","end","?"};
        if(mode.equals("router-ospf"))return new String[]{"network","router-id","exit","end","?"};
        if(mode.equals("router-eigrp"))return new String[]{"network","no auto-summary","exit","end","?"};
        if(mode.equals("line"))return new String[]{"login","password","logging synchronous","exec-timeout","exit","end","?"};
        if(mode.equals("dhcp"))return new String[]{"network","default-router","dns-server","exit","end","?"};
        if(mode.equals("acl"))return new String[]{"permit","deny","exit","end","?"};
        return new String[]{"exit","?"};
    }
    String complete(String line){
        String t=line.trim();if(t.length()==0)return line;
        String[] toks=t.split("\\s+");String last=toks[toks.length-1].toLowerCase();
        // interface name completion
        if(toks.length>=2&&(abbr(toks[0].toLowerCase(),"interface"))){
            ArrayList<String> cand=new ArrayList<String>();
            for(Iface f:d.ifaces)if(f.name.toLowerCase().startsWith(last))cand.add(f.name);
            if(cand.size()==1)return toks[0]+" "+cand.get(0);
            if(cand.size()>1)return line+"\n"+join(cand);
            return line;}
        ArrayList<String> cand=new ArrayList<String>();
        for(String c:commandsForMode())if(c.toLowerCase().startsWith(t.toLowerCase()))cand.add(c);
        if(cand.size()==1)return cand.get(0)+(needsArg(cand.get(0))?" ":"");
        if(cand.size()>1){
            // common prefix
            String pre=cand.get(0);for(String c:cand){int i=0;while(i<pre.length()&&i<c.length()&&pre.charAt(i)==c.charAt(i))i++;pre=pre.substring(0,i);}
            if(pre.length()>t.length())return pre;
            return line+"\n"+join(cand);}
        return line;
    }
    boolean needsArg(String c){return c.equals("hostname")||c.equals("interface")||c.equals("vlan")||c.startsWith("ip route")
        ||c.startsWith("network")||c.startsWith("switchport access")||c.equals("name")||c.startsWith("ip address");}
    static String join(List<String> l){StringBuilder b=new StringBuilder();for(String s:l){if(b.length()>0)b.append("  ");b.append(s);}return b.toString();}

    String exec(String raw){
        // QC4/QC5: per-line independent like IOS; a failed line
        // never pauses later legal lines, unknown commands
        // report themselves (not the previous line's error).
        return execInner(raw);
    }
    String execInner(String raw){
        String line=raw.trim();
        if(awaiting.length()>0){
            String want=awaiting.equals("enable")
                ?(d.enableSecret.length()>0?d.enableSecret:d.enablePassword)
                :d.linePassword;
            String kind=awaiting;awaiting="";
            if(want.length()>0&&line.equals(want)){
                if(kind.equals("enable"))mode="priv";
                return "";}
            return kind.equals("enable")?"% Bad secrets"
                :"\n% Login invalid\n\nUser Access Verification";}
        if(line.length()==0)return "";
        history.add(line);
        if(line.equals("?")||line.endsWith(" ?"))return helpFor(line);
        String[] toks=line.split("\\s+");
        String c0=toks[0].toLowerCase();
        try{
            if(c0.equals("exit")||(c0.length()>=2&&abbr(c0,"exit"))){if(toks.length>1)return "% Invalid input detected at '^' marker.";return doExit();}
            if(mode.equals("priv")&&c0.equals("c"))
                return "% Ambiguous command: \"c\"（configure / copy，请写更长前缀）";
            if(c0.equals("end")||(c0.length()>=2&&abbr(c0,"end")
                    &&!mode.equals("user")&&!mode.equals("priv"))){
                if(!mode.equals("user")&&!mode.equals("priv")){mode="priv";curIf=null;curIfs.clear();}return "";}
            if(abbr(c0,"enable")&&mode.equals("user")){
                if(toks.length>1)return "% Invalid input detected at '^' marker.";
                if(d.enableSecret.length()>0||d.enablePassword.length()>0){
                    awaiting="enable";return "Password:";}
                mode="priv";return "";}
            if(abbr(c0,"disable")&&mode.equals("priv")){if(toks.length>1)return "% Invalid input detected at '^' marker.";mode="user";return "";}
            if(abbr(c0,"configure")&&mode.equals("config"))return "";
            if(abbr(c0,"configure")&&(mode.equals("priv"))){
                if(toks.length==2&&abbr(toks[1].toLowerCase(),"terminal")){mode="config";return "Enter configuration commands, one per line.  End with CNTL/Z.";}
                return "% Incomplete command.";}
            if(abbr(c0,"show")||(c0.equals("do")&&toks.length>1&&abbr(toks[1].toLowerCase(),"show"))){
                String[] st=c0.equals("do")?Arrays.copyOfRange(toks,1,toks.length):toks;
                return doShow(st);}
            if(abbr(c0,"ping")){if(toks.length!=2)return "% Invalid input detected at '^' marker.（ping <目标>）";return doPing(toks[1],false);}
            if(abbr(c0,"traceroute")){if(toks.length!=2)return "% Invalid input detected at '^' marker.（traceroute <目标>）";return doPing(toks[1],true);}
            if((abbr(c0,"copy")||abbr(c0,"write"))&&!mode.equals("priv"))
                return "% Invalid input detected at '^' marker.（需特权模式）";
            if(abbr(c0,"copy")||abbr(c0,"write")){
                String low=line.toLowerCase();
                boolean toStartup=abbr(c0,"write")||low.contains("startup")
                    ||(toks.length>=3&&abbr(toks[1].toLowerCase(),"running-config")
                        &&abbr(toks[2].toLowerCase(),"startup-config"));
                if(toStartup){
                    d.startupConfig=showRun();
                    d.logLines.add("%SYS-5-CONFIG_I: Configured from console by console");
                    return "Building configuration...\n[OK]";}
                return "% 用法: copy running-config startup-config / write memory";}
            if(abbr(c0,"erase")&&!mode.equals("priv"))
                return "% Invalid input detected at '^' marker.（需特权模式）";
            if(abbr(c0,"erase")&&(line.toLowerCase().contains("startup")
                ||(toks.length>=2&&abbr(toks[1].toLowerCase(),"startup-config")))){
                d.startupConfig="";return "Erasing the nvram filesystem will remove all files! [OK]";}
            if(mode.equals("config"))return execConfig(toks,line);
            if(mode.equals("if"))return execIf(toks,line);
            if(mode.equals("vlan"))return execVlan(toks);
            if(mode.equals("router-rip"))return execRip(toks);
            if(mode.equals("router-ospf"))return execOspf(toks);
            if(mode.equals("router-eigrp"))return execEigrp(toks);
            if(mode.equals("line"))return execLine(toks);
            if(mode.equals("dhcp"))return execDhcp(toks);
            if(mode.equals("acl"))return execAcl(toks);
            if(mode.equals("user")||mode.equals("priv"))
                return "% Invalid input detected at '^' marker.";
            return "% Invalid input detected at '^' marker.";
        }catch(Exception e){return "% Error: "+e.getMessage();}
    }
    String doExit(){
        if(mode.equals("user")){exited=true;return "";}
        if(mode.equals("priv")){mode="user";return "";}
        if(mode.equals("config")){mode="priv";return "";}
        mode="config";curIf=null;curIfs.clear();return "";
    }
    String help(){return helpFor("?");}
    String helpFor(String line){
        String pre=line.equals("?")?"":line.substring(0,line.length()-1).trim().toLowerCase();
        StringBuilder b=new StringBuilder();
        if(pre.length()>0){
            String[] pt=pre.split("\\s+");
            if(abbr(pt[0],"show")){
                String[] shows=d.type==DevType.SWITCH
                    ?new String[]{"show running-config","show startup-config","show vlan brief","show interfaces trunk","show interfaces status","show interfaces <接口> switchport","show mac address-table","show spanning-tree","show cdp neighbors","show ip interface brief","show arp","show clock","show logging","show version"}
                    :new String[]{"show running-config","show startup-config","show ip route","show ip interface brief","show interfaces <接口>","show ip ospf neighbor","show ip ospf database","show ip ospf interface","show ip protocols","show ip dhcp binding","show ip nat translations","show access-lists","show cdp neighbors","show arp","show clock","show logging","show version"};
                for(String c:shows)if(pt.length<2||c.startsWith(pre)||abbr(pt[pt.length-1],
                    c.split(" ").length>pt.length-1?c.split(" ")[pt.length-1]:""))
                    b.append("  ").append(c).append("\n");
                return b.toString().trim();}
            if(pt[0].equals("ip")){
                String[] ips=mode.equals("if")
                    ?new String[]{"ip address <IP> <掩码>","ip helper-address <服务器IP>","ip nat inside","ip nat outside","ip access-group <ACL> in|out"}
                    :new String[]{"ip route <网段> <掩码> <下一跳>","ip dhcp pool <名>","ip dhcp excluded-address <起> <止>","ip nat inside source list <ACL> interface <口> overload","ip access-list standard|extended <名>","ip default-gateway <IP>"};
                for(String c:ips)b.append("  ").append(c).append("\n");
                return b.toString().trim();}
            if(abbr(pt[0],"interface")){
                for(Iface f:d.ifaces)b.append("  ").append(f.name).append("\n");
                b.append("  range <起接口>-<止号>  （批量，如 range FastEthernet0/3-5）\n");
                return b.toString().trim();}
            if(abbr(pt[0],"switchport")){
                return "  switchport mode access|trunk\n  switchport access vlan <id>\n"
                    +"  switchport trunk allowed vlan <列表|all>\n  switchport trunk native vlan <id>";}
            if(abbr(pt[0],"router")){
                return d.type==DevType.SWITCH
                    ?"  （交换机模式无 router 命令；配 VLAN/interface/SVI）"
                    :"  router rip\n  router ospf <进程号>\n  router eigrp <AS号>";}
            if(pt[0].equals("no")){
                for(String c:commandsForMode())b.append("  no ").append(c).append("\n");
                return b.toString().trim();}
        }
        b.append(d.type==DevType.SWITCH?"交换机":"路由器").append(" ").append(d.name)
         .append("（").append(d.model()).append("）").append(prompt()).append(" 可用命令：\n");
        for(String c:commandsForMode())b.append("  ").append(c).append("\n");
        b.append("  （命令支持唯一前缀缩写，如 conf t / int fa0/0 / sh ip int br）");
        return b.toString().trim();
    }
    String execConfig(String[] toks,String line){
        String c0=toks[0].toLowerCase();
        boolean no=c0.equals("no");String[] t=no?Arrays.copyOfRange(toks,1,toks.length):toks;
        if(t.length==0)return "% Incomplete command.";
        String k=t[0].toLowerCase();
        if(abbr(k,"hostname")){
            if(no){d.name=d.defaultName.length()>0?d.defaultName:d.name;return "";}
            if(t.length==2){
                for(Device o:p.devices)
                    if(o!=d&&o.name.equalsIgnoreCase(t[1]))
                        return "% 设备名「"+t[1]+"」已被占用，hostname 不能与其它设备重名";
                d.name=t[1];return "";} if(t.length>2)return "% Invalid input detected at '^' marker.";
            return "% Incomplete command.";}
        if(abbr(k,"default")&&t.length>=3&&abbr(t[1].toLowerCase(),"interface")){
            Iface f=d.iface(normIface(joinRest(t,2)));
            if(f==null)return "% Invalid interface: "+normIface(joinRest(t,2));
            String nm=f.name,par=f.parent;
            Iface fresh=new Iface(nm);fresh.parent=par;
            fresh.up=d.type==DevType.SWITCH||nm.startsWith("Vlan");
            d.ifaces.set(d.ifaces.indexOf(f),fresh);
            if(curIf==f)curIf=fresh;
            return "Interface "+nm+" set to default configuration";}
        if(abbr(k,"interface")&&t.length>=2){
            if(no){
                String name=normIface(joinRest(t,1));
                Iface f=d.iface(name);
                if(f==null)return "% Invalid interface: "+name;
                if(f.parent.length()==0&&!name.startsWith("Vlan"))
                    return "% 物理接口不能删除（可用 default interface "+name+" 恢复默认）";
                d.ifaces.remove(f);
                p.links.removeIf(l->(l.aDev==d.id&&l.aIf.equalsIgnoreCase(name))
                    ||(l.bDev==d.id&&l.bIf.equalsIgnoreCase(name)));
                return "";}
            return enterInterface(t,1);}
        if(abbr(k,"vlan")){if(t.length!=2)return "% Invalid input detected at '^' marker.（vlan <id>）";
            int id;try{id=Integer.parseInt(t[1]);}catch(Exception e){return "% VLAN ID 必须是数字";}
            if(id<1||id>4094)return "% VLAN ID 范围 1-4094";
            if(no){if(id==1)return "% Default VLAN 1 may not be deleted.";
                d.vlans.remove(id);
                d.logLines.add("%SW_VLAN-4-VLAN_DELETE: VLAN "+id
                    +" deleted; member ports are now inactive");
                return "";}
            if(!d.vlans.containsKey(id))d.vlans.put(id,"VLAN"+String.format("%04d",id));
            curVlan=id;mode="vlan";return "";}
        if(k.equals("ip")&&t.length>=2){
            String k2=t[1].toLowerCase();
            if(abbr(k2,"route")){
                if(t.length<5||t.length>6)return "% Invalid input detected at '^' marker.（ip route <目标网络> <掩码> <下一跳IP|接口> [管理距离]）";
                if(no){d.staticRoutes.removeIf(r->r.net.equals(t[2])&&r.mask.equals(t[3]));return "";}
                if(!Ip.valid(t[2]))return "% IP 地址格式错误";
                if(!Ip.validMask(t[3]))return "% 掩码 "+t[3]+" 非连续/不合法，静态路由未添加";
                String nh="",ei="";
                if(Ip.valid(t[4]))nh=t[4];
                else if(t[4].matches("[0-9.]+"))
                    return "% 下一跳 IP 非法: "+t[4]+"（不是合法 IPv4 地址，检查下一跳 IP，不要查接口名），静态路由未添加";
                else ei=normIface(t[4]);
                // D1: ip route <net> <mask> <iface> <next-hop> keeps BOTH
                if(t.length==6){
                    if(ei.length()>0&&Ip.valid(t[5]))nh=t[5];
                    else if(ei.length()>0&&t[5].matches("[0-9.]+"))
                        return "% 下一跳 IP 非法: "+t[5]+"，静态路由未添加";
                    else if(!t[5].matches("[0-9]{1,3}"))
                        return "% Invalid input detected at '^' marker.（第 6 个参数应为下一跳 IP 或管理距离）";}
                d.staticRoutes.removeIf(r->r.net.equals(t[2])&&r.mask.equals(t[3]));
                d.staticRoutes.add(new RouteCfg(t[2],t[3],nh,ei));
                if(nh.length()>0){
                    Iface cf=eng.connectedIfaceFor(d,nh);
                    Device owner=eng.deviceByIp(nh);
                    if(cf==null)return "%Warning: next hop "+nh
                        +" is not directly connected; route "+t[2]+"/"+Ip.prefixLen(t[3])
                        +" will not be installed until the next hop is reachable"
                        +"（下一跳必须是直连网段地址）";
                    if(owner!=null&&owner.isEnd())return "%Warning: next hop "+nh
                        +" belongs to end device "+owner.name
                        +"; a PC cannot forward packets, route will not be installed"
                        +"（下一跳不能是 PC）";
                }
                if(ei.length()>0){
                    Iface xf=d.iface(ei);
                    if(xf==null)return "%Warning: exit interface "+ei+" does not exist; route will not be installed（出口接口不存在，检查接口名）";
                    if(!xf.up)return "%Warning: exit interface "+ei+" is shutdown; route will not be installed until no shutdown（出口接口未开启）";
                    if(!xf.hasIp()&&!ei.startsWith("Serial"))
                        return "%Warning: exit interface "+ei+" has no IP address; on Ethernet an exit-only route ARPs the destination directly and usually needs a next-hop instead（出口接口无 IP，以太网出口型静态路由多半应改下一跳）";}
                return "";}
            if(abbr(k2,"dhcp")){
                if(t.length>=4&&abbr(t[2].toLowerCase(),"pool")){
                    if(no){d.dhcpPools.remove(t[3]);return "";}
                    if(!d.dhcpPools.containsKey(t[3]))d.dhcpPools.put(t[3],new DhcpPool(t[3]));
                    curPool=t[3];mode="dhcp";return "";}
                if(t.length>=4&&abbr(t[2].toLowerCase(),"excluded-address")){
                    String a=t[3],b=t.length>=5?t[4]:t[3];
                    if(!Ip.valid(a)||!Ip.valid(b))
                        return "% ip dhcp excluded-address 需要合法 IP，例: ip dhcp excluded-address 192.168.1.1 192.168.1.10";
                    if(no)d.dhcpExcluded.removeIf(e->e[0].equals(a));else d.dhcpExcluded.add(new String[]{a,b});
                    return "";}}
            if(abbr(k2,"nat")&&t.length>=5&&abbr(t[2].toLowerCase(),"inside")
                &&abbr(t[3].toLowerCase(),"source")){
                // ip nat inside source list 1 interface g0/1 overload
                // ip nat inside source static 192.168.1.10 200.0.0.10
                if(t.length>=7&&abbr(t[4].toLowerCase(),"static")){
                    if(no){d.natCfgs.removeIf(n->n.insideLocal.equals(t[5]));return "";}
                    if(!Ip.valid(t[5])||!Ip.valid(t[6]))
                        return "% ip nat inside source static 需要两个合法 IP（内部本地 内部全局）";
                    NatCfg n=new NatCfg();n.insideLocal=t[5];n.insideGlobal=t[6];d.natCfgs.add(n);return "";}
                if(t.length>=6&&abbr(t[4].toLowerCase(),"list")){
                    if(no){d.natCfgs.removeIf(n->n.acl.equals(t[5]));return "";}
                    NatCfg n=new NatCfg();n.acl=t[5];
                    for(int i=6;i<t.length;i++){
                        if(abbr(t[i].toLowerCase(),"interface")&&i+1<t.length)n.iface=normIface(t[i+1]);
                        if(abbr(t[i].toLowerCase(),"overload"))n.overload=true;
                        if(abbr(t[i].toLowerCase(),"pool")&&i+2<t.length){n.poolStart=t[i+1];n.poolEnd=t[i+2];}}
                    d.natCfgs.removeIf(x->x.acl.equals(n.acl)&&x.insideLocal.length()==0);
                    d.natCfgs.add(n);return "";}}
            if(abbr(k2,"access-list")&&t.length>=3){
                String type="standard",name=t[2];
                if(t[2].equalsIgnoreCase("standard")||t[2].equalsIgnoreCase("extended")){
                    type=t[2].toLowerCase();
                    if(t.length<4)return "% Incomplete command.";
                    name=t[3];}
                if(no){d.acls.remove(name);d.aclTypes.remove(name);return "";}
                if(!d.acls.containsKey(name))d.acls.put(name,new ArrayList<AclRule>());
                d.aclTypes.put(name,type);
                curAcl=name;mode="acl";return "";}
            if(abbr(k2,"default-gateway")){
                if(no){d.gateway="";return "";}
                if(t.length==3&&Ip.valid(t[2])){d.gateway=t[2];return "";}
                return "% 用法: ip default-gateway <IP>";}
            if(abbr(k2,"routing")){if(t.length!=2)return "% Invalid input detected at '^' marker.";
                if(d.type==DevType.SWITCH&&!d.isL3Switch())
                    return "% "+d.model()+" 是二层交换机，不支持 ip routing（三层需 3560/3650）";
                d.ipRouting=!no;return "";}}
        if(abbr(k,"router")&&t.length>=2){
            if(abbr(t[1].toLowerCase(),"rip")){if(t.length!=2)return "% Invalid input detected at '^' marker.";if(t.length!=2)return "% Invalid input detected at '^' marker.";if(no){d.ripOn=false;d.ripNets.clear();return "";}d.ripOn=true;mode="router-rip";return "";}
            if(abbr(t[1].toLowerCase(),"ospf")){if(t.length>3)return "% Invalid input detected at '^' marker.";int pid=t.length>=3?parseInt(t[2],-1):1;
                if(pid<1||pid>65535)return "% OSPF 进程号必须是 1-65535 的整数，例: router ospf 1";
                if(no){d.ospfOn=false;d.ospfNets.clear();return "";}d.ospfOn=true;d.ospfPid=pid;mode="router-ospf";return "";}
            if(abbr(t[1].toLowerCase(),"eigrp")){
                if(t.length!=3)return "% Incomplete command.（router eigrp <AS号>）";
                int as=parseInt(t[2],-1);if(as<1)return "% EIGRP AS 号必须是正整数";
                if(no){d.eigrpOn=false;d.eigrpNets.clear();d.eigrpAs=0;return "";}
                d.eigrpOn=true;d.eigrpAs=as;mode="router-eigrp";return "";}
            if(abbr(t[1].toLowerCase(),"bgp"))
                return "% BGP is not supported in this simulator（本模拟器不支持 BGP，未做任何配置）";
            if(t[1].equalsIgnoreCase("isis"))
                return "% IS-IS is not supported in this simulator（本模拟器不支持 IS-IS，未做任何配置）";}
        if(abbr(k,"access-list")&&t.length>=2){
            String name=t[1];
            if(no&&t.length==2){d.acls.remove(name);d.aclTypes.remove(name);return "";}
            if(t.length<4)return "% Incomplete command.";
            AclRule r=parseAclRule(t,2,d.acls.containsKey(name)?(d.acls.get(name).size()+1)*10:10);
            if(r==null)return "% ACL 格式错误，例: access-list 1 permit 192.168.1.0 0.0.0.255";
            if(no){
                ArrayList<AclRule> rules=d.acls.get(name);
                if(rules!=null){rules.removeIf(x->x.permit==r.permit
                    &&x.anySrc==r.anySrc&&x.srcNet.equals(r.srcNet)&&x.srcWild.equals(r.srcWild)
                    &&x.anyDst==r.anyDst&&x.dstNet.equals(r.dstNet)&&x.dstWild.equals(r.dstWild));
                    if(rules.isEmpty()){d.acls.remove(name);d.aclTypes.remove(name);}}
                return "";}
            if(!d.acls.containsKey(name))d.acls.put(name,new ArrayList<AclRule>());
            d.acls.get(name).add(r);return "";}
        if(abbr(k,"enable")&&t.length>=2){
            if(abbr(t[1].toLowerCase(),"secret")){
                if(no){d.enableSecret="";return "";}
                if(t.length<3)return "% Incomplete command.（enable secret <密码>）";
                d.enableSecret=t[t.length-1];
                return "";}
            if(abbr(t[1].toLowerCase(),"password")){
                if(no){d.enablePassword="";return "";}
                if(t.length<3)return "% Incomplete command.（enable password <密码>）";
                d.enablePassword=t[t.length-1];
                return "";}
            return "% Invalid input detected at '^' marker.";}
        if(abbr(k,"line")){
            if(t.length>=2&&!(abbr(t[1].toLowerCase(),"console")
                ||abbr(t[1].toLowerCase(),"vty")||abbr(t[1].toLowerCase(),"aux")))
                return "% Invalid input detected at '^' marker.（line console 0 / line vty 0 4）";
            mode="line";return "";}
        if(abbr(k,"service")&&t.length>=2){
            if(abbr(t[1].toLowerCase(),"password-encryption")){
                if(t.length!=2)return "% Invalid input detected at '^' marker.";
                d.servicePwEnc=!no;return "";}
            return "% Invalid input detected at '^' marker.";}
        if(abbr(k,"banner")){
            if(no){d.banner="";return "";}
            if(t.length<3)return "% Incomplete command.（banner motd #文本#）";
            StringBuilder bb=new StringBuilder();
            for(int i=2;i<t.length;i++){if(bb.length()>0)bb.append(" ");bb.append(t[i]);}
            d.banner=bb.toString().replace("#","").trim();return "";}
        if(abbr(k,"spanning-tree")){
            if(d.type!=DevType.SWITCH)return "% 只有交换机运行 spanning-tree";
            if(t.length>=3&&abbr(t[1].toLowerCase(),"mode")){
                String m=t[2].toLowerCase();
                if(!(m.equals("pvst")||m.equals("rapid-pvst")||m.equals("mst")))
                    return "% spanning-tree mode 应为 pvst|rapid-pvst|mst";
                d.stpMode=no?"pvst":m;return "";}
            return "% spanning-tree 用法: spanning-tree mode pvst|rapid-pvst|mst（接口下 spanning-tree portfast）";}
        if(abbr(k,"cdp")){
            if(t.length>=2&&abbr(t[1].toLowerCase(),"run")){d.cdpOn=!no;return "";}
            return "% cdp 用法: cdp run / no cdp run";}
        if(k.equals("ssid")||abbr(k,"ssid")){
            if(d.type!=DevType.AP&&d.type!=DevType.WIRELESS)
                return "% 只有 AP/无线路由器可配 SSID";
            if(t.length<2)return "% Incomplete command.（ssid <名称>）";
            d.ssid=no?"YuTracer-WiFi":t[1];return "";}
        if(abbr(k,"channel")){
            if(d.type!=DevType.AP&&d.type!=DevType.WIRELESS)
                return "% 只有 AP/无线路由器可配信道";
            int ch=t.length>=2?parseInt(t[1],-1):-1;
            if(ch<1||ch>13)return "% 信道范围 1-13";
            d.wifiChannel=ch;return "";}
        if(abbr(k,"encryption")){
            if(d.type!=DevType.AP&&d.type!=DevType.WIRELESS)
                return "% 只有 AP/无线路由器可配加密";
            if(t.length<2)return "% encryption <开放|WEP|WPA2> [密码]";
            String e=t[1].toUpperCase();
            if(!(e.equals("WPA2")||e.equals("WEP")||t[1].equals("开放")))
                return "% encryption 应为 开放|WEP|WPA2";
            d.wifiSecurity=t[1].equals("开放")?"开放":e;
            if(t.length>=3)d.wifiPassword=t[2];
            return "";}
        return "% Invalid input detected at '^' marker.";
    }

    // interface [range] <name> — also valid inside config-if (IOS switches
    // context), and batch range Fa0/3-5 / Fa0/3 - 5 / Fa0/3,Fa0/5
    String enterInterface(String[] t,int from){
        StringBuilder joined=new StringBuilder();
        for(int i=from;i<t.length;i++){if(joined.length()>0)joined.append(" ");joined.append(t[i]);}
        String spec=joined.toString().trim();
        ArrayList<Iface> targets=new ArrayList<Iface>();
        if(spec.toLowerCase().startsWith("range")){
            String rest=spec.substring(5).trim();
            for(String part:rest.split(",")){
                String pp=part.trim().replace(" ","");
                int dash=pp.lastIndexOf('-');
                if(dash>0&&pp.substring(dash+1).matches("\\d+")){
                    String base=normIface(pp.substring(0,dash));
                    int slash=base.lastIndexOf('/');
                    if(slash<0)return "% Invalid interface range: "+part.trim();
                    int start=parseInt(base.substring(slash+1),-1);
                    int end=parseInt(pp.substring(dash+1),-1);
                    if(start<0||end<start)return "% Invalid interface range: "+part.trim();
                    for(int n=start;n<=end;n++){
                        Iface f=d.iface(base.substring(0,slash+1)+n);
                        if(f==null)return "% Invalid interface: "+base.substring(0,slash+1)+n
                            +"（show ip interface brief 查看接口）";
                        targets.add(f);}
                }else{
                    Iface f=resolveIface(pp);
                    if(f==null)return "% Invalid interface: "+normIface(pp)
                        +"（show ip interface brief 查看接口）";
                    targets.add(f);}
            }
            if(targets.isEmpty())return "% Incomplete command.";
        }else{
            Iface f=resolveIface(spec.replace(" ",""));
            if(f==null)return "% Invalid interface: "+normIface(spec.replace(" ",""))
                +"（show ip interface brief 查看接口）";
            targets.add(f);
        }
        curIfs=targets;curIf=targets.get(0);mode="if";return "";
    }
    Iface resolveIface(String raw){
        String name=raw.toLowerCase().startsWith("loopback")?("Loopback"+raw.substring(8)):normIface(raw);
        Iface f=d.iface(name);
        if(f!=null)return f;
        int dot=name.lastIndexOf('.');
        if(dot>0){String parent=name.substring(0,dot);Iface par=d.iface(parent);
            if(par!=null){f=new Iface(name);f.parent=parent;f.up=true;d.ifaces.add(f);return f;}}
        if(name.toLowerCase().startsWith("loopback")){
            String num=name.substring(8);
            if(num.matches("\\d+")){String ln="Loopback"+num;
                f=d.iface(ln);if(f!=null)return f;
                f=new Iface(ln);f.up=true;d.ifaces.add(f);return f;}
            return null;}
        // SVI created on demand: interface Vlan10
        if(name.startsWith("Vlan")&&d.type==DevType.SWITCH){
            int v=parseInt(name.substring(4),-1);
            if(v>=1&&v<=4094){f=new Iface(name);f.up=true;d.ifaces.add(f);
                if(!d.vlans.containsKey(v))d.vlans.put(v,"VLAN"+String.format("%04d",v));
                return f;}}
        return null;
    }
    String execLine(String[] toks){
        String c0=toks[0].toLowerCase();
        boolean no=c0.equals("no");
        String[] t=no?Arrays.copyOfRange(toks,1,toks.length):toks;
        if(t.length==0)return "% Incomplete command.";
        String k=t[0].toLowerCase();
        if(abbr(k,"password")){d.linePassword=no||t.length<2?"":t[1];return "";}
        if(abbr(k,"login"))return "";
        if(abbr(k,"logging"))return "";
        if(abbr(k,"exec-timeout"))return "";
        if(abbr(k,"transport"))return "";
        return "% Invalid input detected at '^' marker."+modeHint();
    }
    String execEigrp(String[] toks){
        String c0=toks[0].toLowerCase();
        if(abbr(c0,"network")&&toks.length>=2){
            String wild=toks.length>=3?toks[2]:"0.0.0.255";
            if(!Ip.valid(toks[1])||!Ip.valid(wild))return "% IP 地址或反掩码格式错误";
            d.eigrpNets.removeIf(n->n[0].equals(toks[1])&&n[1].equals(wild));
            d.eigrpNets.add(new String[]{toks[1],wild});return "";}
        if(c0.equals("no")&&toks.length>=3&&abbr(toks[1].toLowerCase(),"network")){
            d.eigrpNets.removeIf(n->n[0].equals(toks[2]));return "";}
        if(c0.equals("no")&&toks.length>=2&&toks[1].startsWith("auto"))return "";
        if(abbr(c0,"passive-interface"))return "";
        if(abbr(c0,"router-id"))return "";
        return "% Invalid input"+modeHint()+"（network <网段> <反掩码> / no auto-summary）";
    }
    static String joinRest(String[] t,int from){StringBuilder b=new StringBuilder();for(int i=from;i<t.length;i++)b.append(t[i]);return b.toString();}
    static int parseInt(String s,int def){try{return Integer.parseInt(s);}catch(Exception e){return def;}}
    AclRule parseAclRule(String[] t,int start,int seq){
        // [seq] permit|deny [ip] src [wild] [dst wild]
        int i=start;int sq=seq;
        if(i<t.length&&t[i].matches("\\d+")&&(i+1<t.length&&(t[i+1].equalsIgnoreCase("permit")||t[i+1].equalsIgnoreCase("deny")))){sq=Integer.parseInt(t[i]);i++;}
        if(i>=t.length)return null;
        boolean permit;if(t[i].equalsIgnoreCase("permit"))permit=true;else if(t[i].equalsIgnoreCase("deny"))permit=false;else return null;i++;
        String proto="ip";
        if(i<t.length&&(t[i].equalsIgnoreCase("ip")||t[i].equalsIgnoreCase("tcp")||t[i].equalsIgnoreCase("udp")||t[i].equalsIgnoreCase("icmp"))){proto=t[i].toLowerCase();i++;}
        AclRule r=new AclRule(sq,permit);r.proto=proto;
        if(i<t.length&&t[i].equalsIgnoreCase("any")){r.anySrc=true;i++;}
        else if(i<t.length&&t[i].equalsIgnoreCase("host")&&i+1<t.length){r.srcNet=t[i+1];r.srcWild="0.0.0.0";i+=2;}
        else if(i+1<t.length&&Ip.valid(t[i])){r.srcNet=t[i];r.srcWild=t[i+1];i+=2;}
        else if(i<t.length&&Ip.valid(t[i])){r.srcNet=t[i];r.srcWild="0.0.0.0";i++;}
        else return null;
        if(i<t.length&&t[i].equalsIgnoreCase("any")){r.anyDst=true;i++;}
        else if(i<t.length&&t[i].equalsIgnoreCase("host")&&i+1<t.length){r.dstNet=t[i+1];r.dstWild="0.0.0.0";i+=2;}
        else if(i+1<t.length&&Ip.valid(t[i])){r.dstNet=t[i];r.dstWild=t[i+1];i+=2;}
        else {r.anyDst=true;}
        // trailing port/established etc allowed only as known keywords
        while(i<t.length){String x=t[i].toLowerCase();
            if(x.equals("eq")||x.equals("gt")||x.equals("lt")||x.equals("neq")){
                if(!(proto.equals("tcp")||proto.equals("udp")))return null;
                if(i+1>=t.length)return null;
                int pv=parseInt(t[i+1],-1);
                if(pv<0||pv>65535)return null;
                r.portOp=x;r.port=pv;i+=2;continue;}
            if(x.equals("established")){if(!proto.equals("tcp"))return null;
                r.established=true;i++;continue;}
            if(x.equals("log")){r.log=true;i++;continue;}
            return null;}
        return r;
    }
    String execAcl(String[] toks){
        AclRule r=parseAclRule(toks,0,(d.acls.get(curAcl).size()+1)*10);
        if(r==null)return "% ACL 格式错误，例: permit ip 192.168.1.0 0.0.0.255 any";
        d.acls.get(curAcl).add(r);return "";
    }
    String execIf(String[] toks,String line){
        String c0=toks[0].toLowerCase();
        if(abbr(c0,"interface")&&toks.length>=2)return enterInterface(toks,1);
        if(curIfs.size()>1){
            ArrayList<Iface> saved=new ArrayList<Iface>(curIfs);
            String out="";
            for(Iface f:saved){curIf=f;curIfs=new ArrayList<Iface>(Arrays.asList(f));
                String r=execIf(toks,line);
                if(r.startsWith("% Invalid")||r.startsWith("% IP")
                    ||r.startsWith("% switchport")||r.startsWith("% Incomplete"))out=r;
                else if(r.length()>0)out=r;}
            curIfs=saved;curIf=saved.get(0);
            return out;
        }
        boolean no=c0.equals("no");
        String[] t=no?Arrays.copyOfRange(toks,1,toks.length):toks;
        if(t.length==0)return "% Incomplete command.";
        String k=t[0].toLowerCase();
        if(abbr(k,"shutdown")){if(t.length!=1)return "% Invalid input detected at '^' marker.";curIf.up=no;
            // D3: no shutdown on an unconnected port is admin-up but
            // line-protocol down; never log a plain "up"
            boolean eff=no&&eng.ifaceUpEff(d,curIf);
            String log=no?(eff?"%LINK-5-CHANGED: Interface "+curIf.name+", changed state to up"
                :"%LINK-5-CHANGED: Interface "+curIf.name+", changed state to up\n"
                 +"%LINEPROTO-5-UPDOWN: Line protocol on Interface "+curIf.name
                 +", changed state to down（未连线/对端 down，down/down）")
                :"%LINK-5-CHANGED: Interface "+curIf.name+", changed state to administratively down";
            d.logLines.add(log);return log;}
        if(k.equals("ip")&&t.length>=2){
            String k2=t[1].toLowerCase();
            if(abbr(k2,"address")){
                if(no){if(t.length!=2)return "% Invalid input detected at '^' marker.";curIf.ip="";curIf.mask="";return "";}
                if(t.length!=4)return "% Invalid input detected at '^' marker.（ip address <IP> <掩码>）";
                if(!Ip.valid(t[2]))return "% IP 地址格式错误";
                {String he=Ip.hostError(t[2],t[3]);if(he.length()>0)return "% "+he+"，未写入";}
                if(d.type==DevType.SWITCH&&!curIf.name.startsWith("Vlan")&&!curIf.routed)
                    return "% IP addresses may not be configured on L2 links."
                        +"（交换机二层口不能配 IP；先 no switchport 改三层口，或用 interface Vlan<N> 配 SVI）";
                curIf.ip=t[2];curIf.mask=t[3];return "";}
            if(abbr(k2,"helper-address")){
                if(no){curIf.helperAddress="";return "";}
                if(t.length!=3||!Ip.valid(t[2]))return "% Invalid input detected at '^' marker.（ip helper-address <DHCP服务器IP>）";
                curIf.helperAddress=t[2];return "";}
            if(abbr(k2,"nat")){if(t.length!=3)return "% Invalid input detected at '^' marker.（ip nat inside|outside）";
                String role=t[2].toLowerCase();
                if(!abbr(role,"inside")&&!abbr(role,"outside"))
                    return "% ip nat 应为 inside 或 outside";
                curIf.natRole=no?"":(abbr(role,"inside")?"inside":"outside");return "";}
            if(abbr(k2,"access-group")){if(t.length!=4)return "% Invalid input detected at '^' marker.（ip access-group <ACL> in|out）";
                if(t[3].equalsIgnoreCase("in"))curIf.aclIn=no?"":t[2];
                else if(t[3].equalsIgnoreCase("out"))curIf.aclOut=no?"":t[2];
                else return "% 方向应为 in 或 out";
                return "";}}
        if(abbr(k,"standby")){
            // standby <group> ip <vip> / standby <group> priority <n>
            if(t.length>=4&&t[2].equalsIgnoreCase("ip")){
                if(no){curIf.standbyIp="";curIf.standbyGroup=0;return "";}
                if(!Ip.valid(t[3]))return "% 虚拟 IP 格式错误";
                curIf.standbyGroup=parseInt(t[1],1);curIf.standbyIp=t[3];return "";}
            if(t.length>=4&&t[2].equalsIgnoreCase("priority")){
                curIf.standbyGroup=parseInt(t[1],1);
                curIf.standbyPriority=parseInt(t[3],100);return "";}
            if(t.length>=3&&t[2].equalsIgnoreCase("preempt"))return "";
            return "% 用法: standby <组号> ip <虚拟IP> | standby <组号> priority <优先级>";}
        if(no&&abbr(k,"switchport")&&t.length==1){
            curIf.routed=true;curIf.swMode="";return "";}
        if(abbr(k,"switchport")){
            if(curIf.routed&&!no){curIf.routed=false;curIf.ip="";curIf.mask="";}
            if(t.length>=3&&abbr(t[1].toLowerCase(),"mode")){
                if(t.length!=3)return "% Invalid input detected at '^' marker.";
                String m=t[2].toLowerCase();
                if(!abbr(m,"access")&&!abbr(m,"trunk"))return "% Invalid input detected at '^' marker.（mode access|trunk）";
                curIf.swMode=no?"":(abbr(m,"access")?"access":"trunk");
                if(no){curIf.accessVlan=1;}
                return "";}
            if(t.length>=4&&abbr(t[1].toLowerCase(),"access")&&abbr(t[2].toLowerCase(),"vlan")){
                if(t.length!=4)return "% Invalid input detected at '^' marker.";int v=parseInt(t[3],-1);if(v<1||v>4094)return "% VLAN ID 错误";
                if(!no&&!d.vlans.containsKey(v))
                    return "% VLAN "+v+" does not exist on "+d.name+"（VLAN "+v+" 不存在，未静默创建；先 vlan "+v+" 创建再划分端口）";
                curIf.accessVlan=no?1:v;curIf.swMode="access";
                return "";}
            if(t.length>=4&&abbr(t[1].toLowerCase(),"trunk")&&abbr(t[2].toLowerCase(),"native")){
                int v=t.length>=5?parseInt(t[4],-1):1;
                if(!no&&(v<1||v>4094))return "% VLAN ID 错误";
                if(!no&&!d.vlans.containsKey(v))
                    return "% VLAN "+v+" does not exist on "+d.name+"（native VLAN "+v+" 不存在，未静默创建；先 vlan "+v+" 创建）";
                curIf.swMode="trunk";curIf.nativeVlan=no?1:v;
                return "";}
            if(t.length>=4&&abbr(t[1].toLowerCase(),"trunk")&&abbr(t[2].toLowerCase(),"allowed")){
                curIf.swMode="trunk";
                if(no){ // no switchport trunk allowed vlan [列表] -> back to all / remove listed
                    if(t.length>=5)for(String x:t[4].split(","))
                        curIf.trunkAllowed.remove(parseInt(x,-1));
                    else curIf.trunkAllowed.clear();
                    return "";}
                if(t.length<5)return "% Incomplete command.";
                String spec=t[4];
                if(abbr(spec.toLowerCase(),"all")){curIf.trunkAllowed.clear();return "";}
                if(abbr(spec.toLowerCase(),"add")&&t.length>=6){
                    for(String x:t[5].split(",")){int v=parseInt(x,-1);
                        if(v<1||v>4094)return "% VLAN ID 错误: "+x;
                        if(!d.vlans.containsKey(v))return "% VLAN "+v+" does not exist on "+d.name+"（trunk allowed 含不存在的 VLAN "+v+"，未写入、未静默创建；先 vlan "+v+" 创建）";}
                    for(String x:t[5].split(","))curIf.trunkAllowed.add(parseInt(x,1));
                    return "";}
                if(abbr(spec.toLowerCase(),"remove")&&t.length>=6){
                    for(String x:t[5].split(","))curIf.trunkAllowed.remove(parseInt(x,-1));
                    return "";}
                if(abbr(spec.toLowerCase(),"none")){curIf.trunkAllowed.clear();
                    curIf.trunkAllowed.add(-1);return "";}
                for(String x:spec.split(",")){int v=parseInt(x,-1);
                    if(v<1||v>4094)return "% VLAN ID 错误: "+x;
                    if(!d.vlans.containsKey(v))return "% VLAN "+v+" does not exist on "+d.name+"（trunk allowed 含不存在的 VLAN "+v+"，未写入、未静默创建；先 vlan "+v+" 创建）";}
                curIf.trunkAllowed.clear();
                for(String x:spec.split(","))curIf.trunkAllowed.add(parseInt(x,1));
                return "";}
            if(t.length>=2&&abbr(t[1].toLowerCase(),"port-security")){
                if(no&&t.length==2){curIf.psOn=false;return "";}
                curIf.psOn=true;
                for(int i=2;i<t.length;i++){
                    if(t[i].equalsIgnoreCase("maximum")&&i+1<t.length){
                        int mx=parseInt(t[i+1],-1);
                        if(mx<1||mx>1024)return "% port-security maximum 范围 1-1024";
                        curIf.psMax=mx;i++;}
                    else if(t[i].equalsIgnoreCase("violation")&&i+1<t.length){
                        String v=t[i+1].toLowerCase();
                        if(!(v.equals("shutdown")||v.equals("restrict")||v.equals("protect")))
                            return "% violation 应为 shutdown|restrict|protect";
                        curIf.psViolation=v;i++;}
                    else if(t[i].equalsIgnoreCase("mac-address"))i++;
                    else return "% switchport port-security [maximum <n>] [violation shutdown|restrict|protect]";}
                return "";}
            if(t.length>=3&&abbr(t[1].toLowerCase(),"trunk")&&abbr(t[2].toLowerCase(),"encapsulation"))
                return "% switchport trunk encapsulation is not supported in this simulator（本模拟器 trunk 固定 dot1Q，未做任何配置）";
            if(t.length>=2&&t[1].equalsIgnoreCase("nonegotiate"))return "";
            return "% switchport 用法: mode access/trunk | access vlan <id> | trunk allowed vlan <列表|all> | trunk native vlan <id>";}
        if(abbr(k,"encapsulation")){
            if(no){curIf.dot1q=0;curIf.encap="";return "";}
            if(t.length<2)return "% Incomplete command.";
            String e=t[1].toLowerCase();
            if(abbr(e,"ppp")){if(t.length!=2)return "% Invalid input detected at '^' marker.";curIf.encap="ppp";return "";}
            if(abbr(e,"hdlc")){curIf.encap="hdlc";return "";}
            if(abbr(e,"dot1q")||e.equals("dot1q")){
                if(t.length<3)return "% 用法: encapsulation dot1Q <vlan id>";
                if(t.length>4)return "% Invalid input detected at '^' marker.";int v=parseInt(t[2],-1);if(v<1)return "% dot1Q VLAN ID 错误";
                curIf.dot1q=v;return "";}
            return "% encapsulation 支持 dot1Q <id> / ppp / hdlc";}
        if(abbr(k,"description")){
            if(no){curIf.desc="";return "";}
            int sp=line.indexOf(' ');
            curIf.desc=sp>=0?line.substring(sp+1).trim():"";return "";}
        if(abbr(k,"duplex")){if(t.length>2)return "% Invalid input detected at '^' marker.";if(!no&&t.length==2&&!abbr(t[1].toLowerCase(),"full")&&!abbr(t[1].toLowerCase(),"half")&&!abbr(t[1].toLowerCase(),"auto"))return "% Invalid input detected at '^' marker.（duplex full|half|auto）";curIf.duplex=no||t.length<2?"Auto":cap(t[1]);return "";}
        if(abbr(k,"speed")){if(t.length>2)return "% Invalid input detected at '^' marker.";curIf.speed=no||t.length<2?"Auto":t[1];return "";}
        if(abbr(k,"bandwidth")){if(t.length>2)return "% Invalid input detected at '^' marker.";curIf.bandwidth=no||t.length<2?"Auto":t[1];return "";}
        if(abbr(k,"mtu")){if(t.length>2)return "% Invalid input detected at '^' marker.";if(no||t.length<2){curIf.mtu=1500;return "";}
            int m=parseInt(t[1],-1);
            if(m<64||m>9216)return "% MTU 范围 64-9216";
            curIf.mtu=m;return "";}
        if(abbr(k,"clock")){
            if(no){curIf.clockRate=0;return "";}
            if(t.length>=3&&abbr(t[1].toLowerCase(),"rate")){
                int r=parseInt(t[2],-1);if(r<=0)return "% clock rate 必须是正整数（bit/s）";
                curIf.clockRate=r;return "";}
            return "% 用法: clock rate <bit/s>，如 clock rate 64000";}
        if(abbr(k,"nameif")){
            if(d.type!=DevType.ASA)return "% nameif 只在 ASA 上可用";
            if(t.length<2)return "% Incomplete command.（nameif inside|outside）";
            curIf.nameif=no?"":t[1];
            if("inside".equals(t[1]))curIf.natRole="inside";
            if("outside".equals(t[1]))curIf.natRole="outside";
            return "";}
        if(abbr(k,"security-level")){
            if(d.type!=DevType.ASA)return "% security-level 只在 ASA 上可用";
            int lv=t.length>=2?parseInt(t[1],-1):-1;
            if(lv<0||lv>100)return "% security-level 范围 0-100";
            curIf.securityLevel=no?-1:lv;return "";}
        if(abbr(k,"channel-group")){
            if(d.type!=DevType.SWITCH)return "% channel-group 只在交换机上可用";
            int g=t.length>=2?parseInt(t[1],-1):-1;
            if(g<1||g>64)return "% channel-group <1-64> mode active|passive|on";
            curIf.channelGroup=no?0:g;
            curIf.channelMode="";
            for(int i=2;i+1<t.length;i++)if(t[i].equalsIgnoreCase("mode"))curIf.channelMode=t[i+1].toLowerCase();
            if(!no&&curIf.channelMode.length()==0)curIf.channelMode="on";
            return "";}
        if(k.equals("ssid")){
            if(d.type!=DevType.AP&&d.type!=DevType.WIRELESS)
                return "% 只有 AP/无线路由器可配 SSID";
            if(t.length<2)return "% Incomplete command.（ssid <名称>）";
            d.ssid=t[1];return "";}
        if(abbr(k,"channel")){
            if(d.type!=DevType.AP&&d.type!=DevType.WIRELESS)
                return "% 只有 AP/无线路由器可配信道";
            int ch=t.length>=2?parseInt(t[1],-1):-1;
            if(ch<1||ch>13)return "% 信道范围 1-13";
            d.wifiChannel=ch;return "";}
        if(abbr(k,"spanning-tree")){
            if(t.length>=2&&abbr(t[1].toLowerCase(),"portfast")){
                curIf.stpPortfast=!no;return "";}
            if(t.length>=2&&(abbr(t[1].toLowerCase(),"bpduguard")||abbr(t[1].toLowerCase(),"guard")))
                return "% spanning-tree "+t[1]+" is not supported in this simulator（未做任何配置）";
            return "% Invalid input detected at '^' marker.（spanning-tree portfast）";}
        return "% Invalid input detected at '^' marker."+modeHint()
            +"（? 看本模式命令）";
    }
    static String cap(String s){return s.length()==0?s
        :Character.toUpperCase(s.charAt(0))+s.substring(1).toLowerCase();}
    String execVlan(String[] toks){
        if(abbr(toks[0].toLowerCase(),"name")){if(toks.length!=2)return "% Invalid input detected at '^' marker.";d.vlans.put(curVlan,toks[1]);return "";}
        // D9: config-vlan can jump straight to another vlan / delete
        if(abbr(toks[0].toLowerCase(),"vlan")&&toks.length==2){
            int v=parseInt(toks[1],-1);
            if(v<1||v>4094)return "% Invalid VLAN id "+toks[1]+"（1-4094）";
            if(!d.vlans.containsKey(v))d.vlans.put(v,"VLAN"+String.format("%04d",v));
            curVlan=v;return "";}
        if(toks[0].equalsIgnoreCase("no")&&toks.length==3
                &&abbr(toks[1].toLowerCase(),"vlan")){
            int v=parseInt(toks[2],-1);
            if(v==1)return "% Default VLAN 1 cannot be deleted";
            if(!d.vlans.containsKey(v))return "% VLAN "+v+" 不存在";
            d.vlans.remove(v);if(curVlan==v){mode="config";curVlan=0;}
            d.logLines.add("%SW_VLAN-4-VLAN_DELETE: VLAN "+v
                +" deleted; member ports are now inactive");
            return ""; }
        // D-11: name the current mode; interface etc. live in (config)#
        return "% Invalid input：当前在 config-vlan 模式（VLAN "+curVlan
            +"），这里只能 name <名称> / vlan <id> / no vlan <id> / exit；配接口先 exit 回 (config)# 再 interface <接口>";
    }
    String modeHint(){
        if(mode.equals("vlan"))return "（当前 config-vlan 模式，先 exit 回 (config)#）";
        if(mode.equals("if"))return "（当前 config-if 模式，exit 回 (config)#）";
        if(mode.startsWith("router-"))return "（当前 "+mode+" 模式，exit 回 (config)#）";
        if(mode.equals("dhcp"))return "（当前 dhcp-config 模式，exit 回 (config)#）";
        if(mode.equals("acl"))return "（当前 config-ext-nacl 模式，exit 回 (config)#）";
        if(mode.equals("line"))return "（当前 config-line 模式，exit 回 (config)#）";
        if(mode.equals("config"))return "（当前 (config)# 模式）";
        return "";}
    String execRip(String[] toks){
        String c0=toks[0].toLowerCase();
        if(abbr(c0,"network")&&toks.length>=2){
            if(!d.ripNets.contains(toks[1]))d.ripNets.add(toks[1]);return "";}
        if(c0.equals("no")&&toks.length>=3&&abbr(toks[1].toLowerCase(),"network")){d.ripNets.remove(toks[2]);return "";}
        if(abbr(c0,"version")){if(toks.length!=2)return "% Invalid input detected at '^' marker.";d.ripVersion=parseInt(toks[1],2);return "";}
        if(c0.equals("no")&&toks.length>=2&&toks[1].startsWith("auto")){d.ripAutoSummary=false;return "";}
        if(abbr(c0,"auto-summary")){d.ripAutoSummary=true;return "";}
        if(abbr(c0,"passive-interface")&&toks.length>=2){
            d.ripPassive.add(normIface(toks[1]));return "";}
        if(c0.equals("no")&&toks.length>=3&&abbr(toks[1].toLowerCase(),"passive-interface")){
            d.ripPassive.remove(normIface(toks[2]));return "";}
        if(abbr(c0,"default-information"))return "";
        if(abbr(c0,"timers"))return "";
        return "% Invalid input"+modeHint()+"（network <网段> / version 2 / no auto-summary）";
    }
    String execOspf(String[] toks){
        String c0=toks[0].toLowerCase();
        if(abbr(c0,"network")&&toks.length>=5){
            // network 10.0.0.0 0.0.0.255 area 0
            int area=0;for(int i=0;i<toks.length;i++)if(toks[i].equalsIgnoreCase("area")&&i+1<toks.length)area=parseInt(toks[i+1],0);
            d.ospfNets.removeIf(o->o.net.equals(toks[1])&&o.wild.equals(toks[2]));
            d.ospfNets.add(new OspfNet(toks[1],toks[2],area));return "";}
        if(c0.equals("no")&&toks.length>=4&&abbr(toks[1].toLowerCase(),"network")){
            d.ospfNets.removeIf(o->o.net.equals(toks[2]));return "";}
        if(abbr(c0,"router-id"))return "";
        return "% Invalid input（network <网段> <反掩码> area <区域>）";
    }
    String execDhcp(String[] toks){
        DhcpPool pool=d.dhcpPools.get(curPool);if(pool==null)return "% 地址池不存在";
        String c0=toks[0].toLowerCase();
        if(abbr(c0,"network")){if(toks.length!=3||!Ip.valid(toks[1])||!Ip.valid(toks[2]))return "% Invalid input detected at '^' marker.（network <网段> <掩码>）";pool.net=toks[1];pool.mask=toks[2];return "";}
        if(abbr(c0,"default-router")){if(toks.length!=2||!Ip.valid(toks[1]))return "% Invalid input detected at '^' marker.";pool.gateway=toks[1];return "";}
        if(abbr(c0,"dns-server")){if(toks.length!=2||!Ip.valid(toks[1]))return "% Invalid input detected at '^' marker.";pool.dns=toks[1];return "";}
        if(abbr(c0,"lease"))return "";
        return "% Invalid input（network / default-router / dns-server）";
    }
    String doPing(String dst,boolean trace){
        Device target=p.devByName(dst);
        if(target!=null){Iface f=target.firstIpIface();if(f!=null)dst=f.ip;}
        SimResult r=eng.ping(d,dst);
        StringBuilder b=new StringBuilder();
        if(trace){
            b.append("Tracing the route to ").append(dst).append("\n\n");
            int i=1;
            for(String h:r.hops)
                b.append(String.format("%3d  %-16s 0 msec 0 msec 0 msec\n",i++,h));
            if(!r.ok){
                b.append(String.format("%3d  * * *\n",i));
                if(r.reason.length()>0)b.append("诊断：").append(r.reason);
            }
            return b.toString().trim();
        }
        b.append("Type escape sequence to abort.\n");
        b.append("Sending 5, 100-byte ICMP Echos to ").append(dst)
         .append(", timeout is 2 seconds:\n");
        if(r.ok)b.append("!!!!!\nSuccess rate is 100 percent (5/5), round-trip min/avg/max = 1/1/1 ms");
        else{
            b.append(".....\nSuccess rate is 0 percent (0/5)");
            if(r.reason.length()>0)b.append("\n诊断：").append(r.reason);
        }
        if(r.natInfo.length()>0)b.append("\n").append(r.natInfo);
        return b.toString();
    }
    static String joinArrow(List<String> l){StringBuilder b=new StringBuilder();for(String s:l){if(b.length()>0)b.append(" -> ");b.append(s);}return b.toString();}

    String doShow(String[] toks){
        // QC7: IOS pipe filters really filter: | include/exclude/begin <text>
        for(int i=0;i<toks.length;i++)if(toks[i].equals("|")){
            if(i+2>=toks.length)return "% Incomplete command.（| include|exclude|begin <文本>）";
            String op=toks[i+1].toLowerCase();
            if(!abbr(op,"include")&&!abbr(op,"exclude")&&!abbr(op,"begin"))
                return "% Invalid input detected at '^' marker.（管道只支持 include/exclude/begin）";
            StringBuilder pat=new StringBuilder();
            for(int j=i+2;j<toks.length;j++){if(pat.length()>0)pat.append(" ");pat.append(toks[j]);}
            String base=doShow(java.util.Arrays.copyOf(toks,i));
            if(base.startsWith("%"))return base;
            StringBuilder out=new StringBuilder();boolean begun=false;
            for(String ln:base.split("\n")){
                boolean hit=ln.toLowerCase().contains(pat.toString().toLowerCase());
                if(abbr(op,"include")&&hit)out.append(ln).append("\n");
                else if(abbr(op,"exclude")&&!hit)out.append(ln).append("\n");
                else if(abbr(op,"begin")){if(hit)begun=true;if(begun)out.append(ln).append("\n");}}
            return out.length()>0?out.toString().trim()
                :"(无匹配行："+pat+"，管道过滤后为空，配置本身未必不存在)";}
        if(toks.length<2)return help();
        if(toks.length>2&&(abbr(toks[1].toLowerCase(),"clock")||abbr(toks[1].toLowerCase(),"logging")||abbr(toks[1].toLowerCase(),"version")||abbr(toks[1].toLowerCase(),"arp")))
            return "% Invalid input detected at '^' marker.";
        String a=toks[1].toLowerCase();
        String rest=joinToks(toks,1).toLowerCase();
        if(abbr(a,"running-config")||a.equals("run")){
            if(toks.length>=4&&abbr(toks[2].toLowerCase(),"interface"))
                return showRunIface(normIface(joinRest(toks,3)));
            return showRun();}
        if(abbr(a,"startup-config")){
            if(d.startupConfig.length()==0)
                return "% Startup-config is not present（尚未保存，先 copy running-config startup-config）";
            if(toks.length>=4&&abbr(toks[2].toLowerCase(),"interface")){
                String want="interface "+normIface(joinRest(toks,3));
                StringBuilder b=new StringBuilder();boolean in=false;
                for(String ln:d.startupConfig.split("\n")){
                    if(ln.equals(want))in=true;
                    else if(in&&(ln.equals("!")||ln.startsWith("interface ")))break;
                    if(in)b.append(ln).append("\n");}
                return b.length()>0?b.toString().trim():"% 接口 "+want+" 不在 startup-config 中";}
            return d.startupConfig;}
        if(abbr(a,"vlan")){
            if(d.type!=DevType.SWITCH)
                return "% Invalid input detected at '^' marker.（"+d.model()
                    +" 不是交换机，没有 VLAN 数据库；show vlan 只在交换机上可用）";
            if(toks.length>=4&&toks[2].equalsIgnoreCase("id"))
                return showVlanId(parseInt(toks[3],-1));
            return showVlan();}
        if(a.startsWith("mac"))return showMac();
        if(abbr(a,"arp"))return showArp();
        if(abbr(a,"cdp"))return showCdp();
        if(abbr(a,"spanning-tree"))return showStp();
        if(abbr(a,"clock"))return new java.text.SimpleDateFormat(
            "HH:mm:ss.SSS zzz EEE MMM d yyyy",java.util.Locale.US).format(new java.util.Date());
        if(abbr(a,"logging"))return showLogging();
        if(abbr(a,"standby"))return showStandby();
        if(a.equals("port-security"))return showPortSecurity();
        if(abbr(a,"etherchannel"))return showEtherchannel();
        if(abbr(a,"nameif"))return showNameif();
        if(abbr(a,"interfaces")||abbr(a,"interface")){
            if(toks.length>=3&&toks[2].equalsIgnoreCase("trunk"))return showTrunk();
            if(toks.length>=3&&toks[2].equalsIgnoreCase("status"))return showIntStatus();
            if(toks.length>=3){
                String name=normIface(toks[2]);
                Iface f=d.iface(name);
                if(f!=null){
                    if(toks.length>=4&&toks[3].equalsIgnoreCase("switchport"))
                        return showSwitchport(f);
                    return showIntDetail(f);}
                if(toks[2].equalsIgnoreCase("switchport"))return showSwitchport(null);
            }
            return showIntStatus();}
        if(a.equals("ip")&&toks.length>=3){
            String b=toks[2].toLowerCase();
            if(abbr(b,"route"))return showRoute(toks.length>=4?toks[3]:null,
                toks.length>=5?toks[4]:null);
            if(abbr(b,"interface")){
                if(toks.length>=4&&!toks[3].equalsIgnoreCase("brief")){
                    Iface f=d.iface(normIface(toks[3]));
                    if(f!=null)return showIpIntDetail(f);}
                return showIpIntBrief();}
            if(abbr(b,"arp"))return showArp();
            if(abbr(b,"dhcp"))return showDhcpBinding();
            if(abbr(b,"nat"))return showNat();
            if(abbr(b,"access-lists")||abbr(b,"access-list"))return showAcls();
            if(abbr(b,"ospf"))return showOspf(toks);
            if(abbr(b,"eigrp"))return showEigrp(toks);
            if(abbr(b,"protocols"))return showProtocols();}
        if(abbr(a,"access-lists")||abbr(a,"access-list"))return showAcls();
        if(abbr(a,"version"))return "YuTracer IOS 模拟（教学版）\n设备 "+d.name
            +"（"+d.model()+"），运行 YuTracer v3.0.5 模拟引擎\n"
            +"Configuration register is 0x2102";
        if(abbr(a,"history")){StringBuilder b=new StringBuilder();for(String h:history)b.append(h).append("\n");return b.toString().trim();}
        if(abbr(a,"users"))return "    Line       User       Host(s)              Idle       Location\n*  0 con 0                 idle                 00:00:00";
        if(abbr(a,"flash")||a.startsWith("flash:"))return "Directory of flash:/\n\n"
            +"    2  -rwx     307871  YuTracer-v3.0.5.bin\n"
            +"64016384 bytes total (63700000 bytes free)";
        return "% Invalid input detected at '^' marker.\n"
            +"支持: running-config [interface X] / startup-config / ip route [前缀] / vlan brief / "
            +"interfaces trunk|status|<接口> [switchport] / ip interface brief / mac address-table / "
            +"arp / cdp neighbors / spanning-tree / clock / logging / ip ospf neighbor|database|interface / "
            +"access-lists / standby / version";
    }
    static String joinToks(String[] t,int from){StringBuilder b=new StringBuilder();
        for(int i=from;i<t.length;i++){if(b.length()>0)b.append(" ");b.append(t[i]);}return b.toString();}
    String showRunIface(String name){
        Iface f=d.iface(name);
        if(f==null)return "% Invalid interface: "+name;
        StringBuilder b=new StringBuilder("Building configuration...\n\n");
        b.append(ifaceConfigText(f));
        return b.toString().trim();}
    String showVlanId(int id){
        if(!d.vlans.containsKey(id))return "% VLAN "+id+" not found in current VLAN database";
        StringBuilder b=new StringBuilder();
        b.append("VLAN Name                             Status    Ports\n")
         .append("---- -------------------------------- --------- -------------------------------\n");
        ArrayList<String> ports=new ArrayList<String>();
        for(Iface f:d.ifaces)if(!f.routed&&!f.name.startsWith("Vlan")
            &&!"trunk".equals(f.swMode)&&f.accessVlan==id)ports.add(shortIf(f.name));
        b.append(String.format("%-4d %-32s active    %s",id,d.vlans.get(id),join(ports)));
        return b.toString();}
    String showCdp(){
        if(!d.cdpOn)return "% CDP is not enabled（no cdp run 已关闭，show cdp neighbors 无输出）";
        StringBuilder b=new StringBuilder("Capability Codes: R - Router, T - Trans Bridge, B - Source Route Bridge\n"
            +"                  S - Switch, H - Host, I - IGMP, r - Repeater, P - Phone\n\n"
            +"Device ID        Local Intrfce     Holdtme    Capability  Platform  Port ID\n");
        boolean any=false;
        for(Link l:p.links){
            int oid=-1;String local="",remote="";
            if(l.aDev==d.id){oid=l.bDev;local=l.aIf;remote=l.bIf;}
            else if(l.bDev==d.id){oid=l.aDev;local=l.bIf;remote=l.aIf;}
            else continue;
            Device o=p.dev(oid);if(o==null)continue;any=true;
            String cap=o.isRouterLike()?"R":(o.type==DevType.SWITCH?"S":(o.type==DevType.HUB?"r":"H"));
            b.append(String.format("%-17s%-18s%-11s%-12s%-10s%s\n",o.name,shortIf(local),
                eng.linkUp(l)?"173":"0",cap,o.model(),shortIf(remote)));}
        if(!any)b.append("（无 CDP 邻居：没有连线）\n");
        return b.toString().trim();}
    String showStp(){
        if(d.type!=DevType.SWITCH)return "% 只有交换机运行 spanning-tree";
        StringBuilder b=new StringBuilder();
        for(Map.Entry<Integer,String> e:d.vlans.entrySet()){
            int v=e.getKey();
            b.append("VLAN").append(String.format("%04d",v)).append("\n")
             .append("  Spanning tree enabled protocol ").append(d.stpMode).append("\n")
             .append("  Root ID    Priority    ").append(32768+v).append("\n")
             .append("             Address     ").append(d.mac().toLowerCase()).append("\n")
             .append("             This bridge is the root\n")
             .append("  Bridge ID  Priority    ").append(32768+v)
             .append("  (priority 32768 sys-id-ext ").append(v).append(")\n")
             .append("             Address     ").append(d.mac().toLowerCase()).append("\n\n")
             .append("Interface        Role Sts Cost      Prio.Nbr Type\n")
             .append("---------------- ---- --- --------- -------- --------------------------------\n");
            for(Iface f:d.ifaces){
                if(f.name.startsWith("Vlan")||f.routed)continue;
                boolean member="trunk".equals(f.swMode)
                    ?(f.trunkAllowed.isEmpty()||f.trunkAllowed.contains(v))
                    :f.accessVlan==v;
                if(!member)continue;
                Link l=p.linkOf(d.id,f.name);
                boolean up=l!=null&&eng.linkUp(l);
                b.append(String.format("%-17s%-5s%-4s%-10s%-9s%s\n",shortIf(f.name),
                    "Desg",up?"FWD":"DIS",f.name.startsWith("Gigabit")?"4":"19",
                    "128.1","P2p"));}
            b.append("\n");}
        return b.toString().trim();}
    String showLogging(){
        StringBuilder b=new StringBuilder("Syslog logging: enabled (0 messages dropped, 0 messages rate-limited)\n"
            +"    Console logging: level debugging\n    Buffer logging: level debugging\n\n"
            +"Log Buffer (4096 bytes):\n");
        if(d.logLines.isEmpty())b.append("（日志为空；接口 up/down、保存配置等事件会记录在此）\n");
        for(String ln:d.logLines)b.append(ln).append("\n");
        return b.toString().trim();}
    String showStandby(){
        StringBuilder b=new StringBuilder();boolean any=false;
        for(Iface f:d.ifaces)if(f.standbyIp.length()>0){any=true;
            b.append(f.name).append(" - Group ").append(f.standbyGroup).append("\n")
             .append("  State is Active\n")
             .append("    Virtual IP address is ").append(f.standbyIp).append("\n")
             .append("    Active virtual MAC address is 0000.0c07.ac")
             .append(String.format("%02x",f.standbyGroup)).append("\n")
             .append("    Priority ").append(f.standbyPriority).append(" (configured ")
             .append(f.standbyPriority).append(")\n");}
        if(!any)b.append("（未配置 HSRP standby）");
        return b.toString().trim();}
    String showTrunk(){
        StringBuilder b=new StringBuilder();
        b.append("Port        Mode         Encapsulation  Status        Native vlan\n");
        ArrayList<Iface> trunks=new ArrayList<Iface>();
        for(Iface f:d.ifaces)if("trunk".equals(f.swMode))trunks.add(f);
        for(Iface f:trunks){
            Link l=p.linkOf(d.id,f.name);
            b.append(String.format("%-12s%-13s%-15s%-14s%d\n",shortIf(f.name),"on","802.1q",
                eng.ifaceUpEff(d,f)?"trunking":"not-trunking",f.nativeVlan));}
        b.append("\nPort        Vlans allowed on trunk\n");
        for(Iface f:trunks)b.append(String.format("%-12s%s\n",shortIf(f.name),
            f.trunkAllowed.isEmpty()?"1-4094":joinInts(f.trunkAllowed)));
        b.append("\nPort        Vlans allowed and active in management domain\n");
        for(Iface f:trunks){ArrayList<Integer> act=new ArrayList<Integer>();
            if(eng.ifaceUpEff(d,f))for(Integer v:d.vlans.keySet())
                if(f.trunkAllowed.isEmpty()||f.trunkAllowed.contains(v))act.add(v);
            b.append(String.format("%-12s%s\n",shortIf(f.name),
                eng.ifaceUpEff(d,f)?joinInts(act):"none（链路 down）"));}
        b.append("\nPort        Vlans in spanning tree forwarding state and not pruned\n");
        for(Iface f:trunks){ArrayList<Integer> act=new ArrayList<Integer>();
            if(eng.ifaceUpEff(d,f))for(Integer v:d.vlans.keySet())
                if(f.trunkAllowed.isEmpty()||f.trunkAllowed.contains(v))act.add(v);
            b.append(String.format("%-12s%s\n",shortIf(f.name),
                eng.ifaceUpEff(d,f)?joinInts(act):"none（链路 down）"));}
        if(trunks.isEmpty())b.append("（没有 trunk 端口）\n");
        return b.toString().trim();}
    static String joinInts(Collection<Integer> c){StringBuilder b=new StringBuilder();
        for(Integer v:c){if(v<0)continue;if(b.length()>0)b.append(",");b.append(v);}
        return b.length()>0?b.toString():"none";}
    String intStatus(Iface f){
        if(f.name.startsWith("Vlan"))return eng.sviActive(d,f)?"connected":"disabled";
        Link l=p.linkOf(d.id,f.parent.length()>0?f.parent:f.name);
        if(!f.up)return "disabled";
        return l!=null&&eng.linkUp(l)?"connected":"notconnect";}
    String showIntStatus(){
        StringBuilder b=new StringBuilder(String.format("%-12s%-18s%-13s%-11s%-7s%-7s%s\n",
            "Port","Name","Status","Vlan","Duplex","Speed","Type"));
        for(Iface f:d.ifaces){
            String vlan=f.routed?"routed":("trunk".equals(f.swMode)?"trunk"
                :(f.name.startsWith("Vlan")?f.name.substring(4):""+f.accessVlan));
            b.append(String.format("%-12s%-18s%-13s%-11s%-7s%-7s%s\n",shortIf(f.name),
                f.desc.length()>18?f.desc.substring(0,18):f.desc,intStatus(f),vlan,
                f.duplex.toLowerCase().startsWith("a")?"a-full":f.duplex.toLowerCase(),
                f.speed.equals("Auto")?"a-100":f.speed,
                f.name.startsWith("Gigabit")?"10/100/1000BaseTX":"10/100BaseTX"));}
        return b.toString().trim();}
    String showSwitchport(Iface only){
        StringBuilder b=new StringBuilder();boolean any=false;
        for(Iface f:d.ifaces){
            if(only!=null&&f!=only)continue;
            if(f.name.startsWith("Vlan"))continue;
            any=true;
            String mode=f.routed?"routed":("trunk".equals(f.swMode)?"trunk":"access");
            b.append("Name: ").append(f.name).append("\n")
             .append("Switchport: ").append(f.routed?"Disabled":"Enabled").append("\n")
             .append("Administrative Mode: ").append(mode).append("\n")
             .append("Operational Mode: ").append(mode).append("\n")
             .append("Administrative Trunking Encapsulation: dot1q\n")
             .append("Access Mode VLAN: ").append(f.accessVlan)
             .append(" (").append(d.vlans.containsKey(f.accessVlan)?d.vlans.get(f.accessVlan):"inactive").append(")\n")
             .append("Trunking Native Mode VLAN: ").append(f.nativeVlan)
             .append(" (").append(d.vlans.containsKey(f.nativeVlan)?d.vlans.get(f.nativeVlan):"inactive").append(")\n")
             .append("Trunking VLANs Enabled: ")
             .append(f.trunkAllowed.isEmpty()?"ALL":joinInts(f.trunkAllowed)).append("\n\n");}
        if(!any)b.append("（无交换端口）");
        return b.toString().trim();}
    String showIntDetail(Iface f){
        Link l=p.linkOf(d.id,f.parent.length()>0?f.parent:f.name);
        boolean up=eng.ifaceUpEff(d,f);
        StringBuilder b=new StringBuilder();
        b.append(f.name).append(" is ").append(f.up?(up?"up":"down"):"administratively down")
         .append(", line protocol is ").append(up?"up":"down").append("\n");
        if(f.desc.length()>0)b.append("  Description: ").append(f.desc).append("\n");
        boolean serial=f.name.startsWith("Serial");
        b.append("  Hardware is ").append(serial?"HDLC serial":f.name.startsWith("Gigabit")?"Gigabit Ethernet":"Fast Ethernet")
         .append(", address is ").append(d.mac().toLowerCase()).append("\n");
        if(serial){
            Link sl=p.linkOf(d.id,f.name);
            Device peer=null;Iface peerIf=null;
            if(sl!=null){int oid=sl.aDev==d.id?sl.bDev:sl.aDev;
                peer=p.dev(oid);if(peer!=null)peerIf=peer.iface(sl.aDev==d.id?sl.bIf:sl.aIf);}
            boolean dce=f.clockRate>0;
            b.append("  Encapsulation ").append(f.encap.length()>0?f.encap.toUpperCase():"HDLC")
             .append(", ").append(dce?"DCE":"DTE")
             .append(dce?", clock rate "+f.clockRate:"")
             .append(peer!=null?", peer "+peer.name+" "+peerIf.name
                 +" ("+(peerIf.clockRate>0?"DCE":"DTE")+")":"（未连线）")
             .append("\n");}
        if(f.hasIp())b.append("  Internet address is ").append(f.ip).append("/")
            .append(Ip.prefixLen(f.mask)).append("\n");
        b.append("  MTU ").append(f.mtu).append(" bytes, BW ")
         .append(f.bandwidth.equals("Auto")?(f.name.startsWith("Serial")?"1544":f.name.startsWith("Gigabit")?"1000000":"100000"):f.bandwidth)
         .append(" Kbit/sec, DLY ").append(f.name.startsWith("Serial")?"20000":"10").append(" usec\n")
         .append(f.name.startsWith("Serial")?"":"  Encapsulation ARPA, loopback not set\n")
         .append("  Duplex: ").append(f.duplex).append(", Speed: ").append(f.speed).append("\n");
        if(f.dot1q>0)b.append("  802.1Q VLAN ").append(f.dot1q).append("\n");
        if("trunk".equals(f.swMode))b.append("  Switchport trunk, native VLAN ")
            .append(f.nativeVlan).append(", allowed ")
            .append(f.trunkAllowed.isEmpty()?"ALL":joinInts(f.trunkAllowed)).append("\n");
        if(d.type==DevType.SWITCH&&!f.routed&&!"trunk".equals(f.swMode)
                &&!f.name.startsWith("Vlan"))
            b.append("  Switchport access VLAN ").append(f.accessVlan)
             .append(d.vlans.containsKey(f.accessVlan)?"":" (inactive)").append("\n");
        if(f.helperAddress.length()>0)b.append("  Helper address is ").append(f.helperAddress).append("\n");
        if(f.standbyIp.length()>0)b.append("  Standby group ").append(f.standbyGroup)
            .append(" virtual IP ").append(f.standbyIp).append("\n");
        return b.toString().trim();}
    String showIpIntDetail(Iface f){
        StringBuilder b=new StringBuilder(showIntDetail(f));
        if(f.aclIn.length()>0)b.append("\n  Inbound access list is ").append(f.aclIn);
        if(f.aclOut.length()>0)b.append("\n  Outbound access list is ").append(f.aclOut);
        if(f.natRole.length()>0)b.append("\n  NAT ").append(f.natRole);
        return b.toString();}
    String routerId(Device r){
        String best="";
        for(Iface f:r.ifaces)if(f.hasIp()&&eng.ifaceUpEff(r,f))
            if(best.length()==0||Ip.parse(f.ip)>Ip.parse(best))best=f.ip;
        return best.length()>0?best:"0.0.0.0";}
    String showOspf(String[] toks){
        if(!d.ospfOn)return "% OSPF is not enabled on this router（未启用 OSPF）";
        String sub=toks.length>=4?toks[3].toLowerCase():"";
        ArrayList<Engine.Adj> adjs=eng.routerAdjacency();
        if(abbr(sub,"neighbor")||sub.length()==0){
            StringBuilder b=new StringBuilder(String.format("%-16s%-4s%-16s%-16s%-14s%s\n",
                "Neighbor ID","Pri","State","Dead Time","Address","Interface"));
            boolean any=false;
            for(Engine.Adj ad:adjs){
                Device nb=null;Iface myIf=null,nbIf=null;
                if(ad.a==d){nb=ad.b;myIf=ad.aIf;nbIf=ad.bIf;}
                else if(ad.b==d){nb=ad.a;myIf=ad.bIf;nbIf=ad.aIf;}
                else continue;
                int[] aa=new int[1],ab=new int[1];
                if(!eng.ospfCovers(ad.a,ad.subnet,aa)||!eng.ospfCovers(ad.b,ad.subnet,ab))continue;
                if(aa[0]!=ab[0])continue;
                any=true;
                boolean iAmDr=Ip.parse(myIf.ip)>Ip.parse(nbIf.ip);
                b.append(String.format("%-16s%-4s%-16s%-16s%-14s%s\n",routerId(nb),"1",
                    iAmDr?"FULL/BDR":"FULL/DR","00:00:31",nbIf.ip,shortIf(myIf.name)));}
            if(!any)b.append("（无 OSPF 邻居：检查 network 宣告、区域与链路）\n");
            return b.toString().trim();}
        if(abbr(sub,"database")){
            StringBuilder b=new StringBuilder();
            TreeSet<Integer> areas=new TreeSet<Integer>();
            for(OspfNet o:d.ospfNets)areas.add(o.area);
            for(Integer area:areas){
                b.append("            OSPF Router with ID (").append(routerId(d))
                 .append(") (Process ID ").append(d.ospfPid).append(")\n\n")
                 .append("                Router Link States (Area ").append(area).append(")\n\n")
                 .append("Link ID         ADV Router      Age         Seq#       Checksum Link count\n");
                for(Device r:p.devices){
                    if(!r.isRouterLike()||!r.ospfOn)continue;
                    boolean inArea=false;
                    for(OspfNet o:r.ospfNets)if(o.area==area)inArea=true;
                    if(!inArea)continue;
                    int links=0;for(Iface f:r.ifaces)if(f.hasIp()&&eng.ifaceUpEff(r,f))links++;
                    b.append(String.format("%-16s%-16s%-12s%-11s%-9s%d\n",routerId(r),routerId(r),
                        "120","0x80000005","0x00A1",links));}
                b.append("\n");}
            return b.toString().trim();}
        if(abbr(sub,"interface")){
            StringBuilder b=new StringBuilder();boolean any=false;
            for(Iface f:d.ifaces){
                if(!f.hasIp())continue;
                int[] ar=new int[1];
                if(!eng.ospfCovers(d,Ip.network(f.ip,f.mask),ar))continue;
                if(toks.length>=5&&!f.name.equalsIgnoreCase(normIface(toks[4])))continue;
                any=true;
                int nbr=0;String dr=f.ip;
                for(Engine.Adj ad:adjs){
                    Device nb=null;Iface nbIf=null;
                    if(ad.a==d&&ad.aIf==f){nb=ad.b;nbIf=ad.bIf;}
                    else if(ad.b==d&&ad.bIf==f){nb=ad.a;nbIf=ad.aIf;}
                    else continue;
                    int[] aa=new int[1],ab=new int[1];
                    if(eng.ospfCovers(ad.a,ad.subnet,aa)&&eng.ospfCovers(ad.b,ad.subnet,ab)
                        &&aa[0]==ab[0]){nbr++;if(Ip.parse(nbIf.ip)>Ip.parse(dr))dr=nbIf.ip;}}
                b.append(f.name).append(" is ").append(eng.ifaceUpEff(d,f)?"up":"down")
                 .append(", line protocol is ").append(eng.ifaceUpEff(d,f)?"up":"down").append("\n")
                 .append("  Internet Address ").append(f.ip).append("/")
                 .append(Ip.prefixLen(f.mask)).append(", Area ").append(ar[0]).append("\n")
                 .append("  Process ID ").append(d.ospfPid).append(", Router ID ")
                 .append(routerId(d)).append(", Network Type BROADCAST, Cost: 10\n")
                 .append("  State ").append(dr.equals(f.ip)?"DR":"BDR")
                 .append(", Priority 1\n")
                 .append("  Designated Router (ID) ").append(dr)
                 .append(", Interface address ").append(dr).append("\n")
                 .append("  Neighbor Count is ").append(nbr)
                 .append(", Adjacent neighbor count is ").append(nbr).append("\n");}
            if(!any)b.append("（没有 OSPF 接口：检查 network 宣告）");
            return b.toString().trim();}
        return "OSPF 进程 "+d.ospfPid+"：已启用，宣告 "+d.ospfNets.size()+" 个网段"
            +"（show ip ospf neighbor / database / interface 查看详情）";}
    String showEigrp(String[] toks){
        if(!d.eigrpOn)return "% EIGRP is not enabled on this router（未启用 EIGRP）";
        StringBuilder b=new StringBuilder("EIGRP-IPv4 Neighbors for AS("+d.eigrpAs+")\n")
            .append(String.format("%-4s%-16s%-16s%-9s%-7s%s\n","H","Address","Interface","Hold","Uptime","SRTT"));
        int h=0;
        for(Engine.Adj ad:eng.routerAdjacency()){
            Device nb=null;Iface myIf=null,nbIf=null;
            if(ad.a==d){nb=ad.b;myIf=ad.aIf;nbIf=ad.bIf;}
            else if(ad.b==d){nb=ad.a;myIf=ad.bIf;nbIf=ad.aIf;}
            else continue;
            if(!nb.eigrpOn||nb.eigrpAs!=d.eigrpAs)continue;
            if(!eng.eigrpOnIface(d,myIf)||!eng.eigrpOnIface(nb,nbIf))continue;
            b.append(String.format("%-4d%-16s%-16s%-9s%-7s%s\n",h++,nbIf.ip,
                shortIf(myIf.name),"13","00:01:00","1"));}
        if(h==0)b.append("（无 EIGRP 邻居：检查 AS 号与 network 宣告）\n");
        return b.toString().trim();}
    String ifaceConfigText(Iface f){
        StringBuilder b=new StringBuilder();
        b.append("interface ").append(f.name).append("\n");
        if(f.desc.length()>0)b.append(" description ").append(f.desc).append("\n");
        if(f.routed)b.append(" no switchport\n");
        if(f.dot1q>0)b.append(" encapsulation dot1Q ").append(f.dot1q).append("\n");
        if(f.encap.length()>0)b.append(" encapsulation ").append(f.encap).append("\n");
        if(f.clockRate>0)b.append(" clock rate ").append(f.clockRate).append("\n");
        if(f.hasIp())b.append(" ip address ").append(f.ip).append(" ").append(f.mask).append("\n");
        if(f.helperAddress.length()>0)b.append(" ip helper-address ").append(f.helperAddress).append("\n");
        if(f.swMode.length()>0){b.append(" switchport mode ").append(f.swMode).append("\n");
            if(f.swMode.equals("access")&&f.accessVlan!=1)b.append(" switchport access vlan ").append(f.accessVlan).append("\n");
            if(f.swMode.equals("trunk")){
                if(f.nativeVlan!=1)b.append(" switchport trunk native vlan ").append(f.nativeVlan).append("\n");
                if(!f.trunkAllowed.isEmpty())
                    b.append(" switchport trunk allowed vlan ")
                     .append(f.trunkAllowed.size()==1&&f.trunkAllowed.contains(-1)
                         ?"none":joinInts(f.trunkAllowed)).append("\n");}}
        if(f.natRole.length()>0)b.append(" ip nat ").append(f.natRole).append("\n");
        if(f.aclIn.length()>0)b.append(" ip access-group ").append(f.aclIn).append(" in\n");
        if(f.aclOut.length()>0)b.append(" ip access-group ").append(f.aclOut).append(" out\n");
        if(f.standbyIp.length()>0)b.append(" standby ").append(f.standbyGroup)
            .append(" ip ").append(f.standbyIp).append("\n")
            .append(" standby ").append(f.standbyGroup).append(" priority ")
            .append(f.standbyPriority).append("\n");
        if(f.nameif.length()>0)b.append(" nameif ").append(f.nameif).append("\n");
        if(f.securityLevel>=0)b.append(" security-level ").append(f.securityLevel).append("\n");
        if(f.psOn)b.append(" switchport port-security maximum ").append(f.psMax)
            .append(" violation ").append(f.psViolation).append("\n");
        if(f.channelGroup>0)b.append(" channel-group ").append(f.channelGroup)
            .append(" mode ").append(f.channelMode).append("\n");
        if(f.stpPortfast)b.append(" spanning-tree portfast\n");
        if(!f.duplex.equals("Auto"))b.append(" duplex ").append(f.duplex.toLowerCase()).append("\n");
        if(!f.speed.equals("Auto"))b.append(" speed ").append(f.speed).append("\n");
        if(!f.bandwidth.equals("Auto"))b.append(" bandwidth ").append(f.bandwidth).append("\n");
        if(f.mtu!=1500)b.append(" mtu ").append(f.mtu).append("\n");
        b.append(f.up?" no shutdown\n":" shutdown\n").append("!\n");
        return b.toString();}
    String showRun(){
        StringBuilder b=new StringBuilder("Building configuration...\n!\nhostname ").append(d.name).append("\n!\n");
        if(d.servicePwEnc)b.append("service password-encryption\n!\n");
        if(d.banner.length()>0)b.append("banner motd #").append(d.banner).append("#\n!\n");
        if(d.ipRouting)b.append("ip routing\n!\n");
        if(d.type==DevType.SWITCH&&!d.stpMode.equals("pvst"))
            b.append("spanning-tree mode ").append(d.stpMode).append("\n!\n");
        if(!d.cdpOn)b.append("no cdp run\n!\n");
        if(d.type==DevType.AP||d.type==DevType.WIRELESS)
            b.append("ssid ").append(d.ssid).append("\nchannel ").append(d.wifiChannel)
             .append("\nencryption ").append(d.wifiSecurity).append(" ********\n!\n");
        if(d.enableSecret.length()>0)b.append("enable secret 5 ").append(md5Hash(d.enableSecret)).append("\n");
        if(d.enablePassword.length()>0)b.append("enable password ")
            .append(d.servicePwEnc?"7 "+type7(d.enablePassword):d.enablePassword).append("\n");
        if(d.enableSecret.length()>0||d.enablePassword.length()>0)b.append("!\n");
        for(Map.Entry<Integer,String> e:d.vlans.entrySet())if(e.getKey()!=1)
            b.append("vlan ").append(e.getKey()).append("\n name ").append(e.getValue()).append("\n!\n");
        for(Iface f:d.ifaces)b.append(ifaceConfigText(f));
        for(RouteCfg r:d.staticRoutes)b.append("ip route ").append(r.net).append(" ").append(r.mask).append(" ")
            .append(r.iface.length()>0&&r.nextHop.length()>0?r.iface+" "+r.nextHop:r.nextHop.length()>0?r.nextHop:r.iface).append("\n");
        if(d.ripOn){b.append("router rip\n version ").append(d.ripVersion).append("\n");
            for(String n:d.ripNets)b.append(" network ").append(n).append("\n");
            for(String pf:d.ripPassive)b.append(" passive-interface ").append(pf).append("\n");
            b.append(d.ripAutoSummary?" auto-summary\n":" no auto-summary\n").append("!\n");}
        if(d.eigrpOn){b.append("router eigrp ").append(d.eigrpAs).append("\n");
            for(String[] n:d.eigrpNets)b.append(" network ").append(n[0]).append(" ").append(n[1]).append("\n");
            b.append(" no auto-summary\n!\n");}
        if(d.ospfOn){b.append("router ospf ").append(d.ospfPid).append("\n");
            for(OspfNet o:d.ospfNets)b.append(" network ").append(o.net).append(" ").append(o.wild).append(" area ").append(o.area).append("\n");b.append("!\n");}
        for(Map.Entry<String,ArrayList<AclRule>> e:d.acls.entrySet()){
            boolean ext=aclIsExtended(e.getKey());
            for(AclRule r:e.getValue())b.append("access-list ").append(e.getKey()).append(" ")
                .append(r.permit?"permit ":"deny ").append(ext?r.proto+" ":"")
                .append(r.anySrc?"any":(r.srcWild.equals("0.0.0.0")?"host "+r.srcNet:r.srcNet+" "+r.srcWild))
                .append(ext?(r.anyDst?" any":(r.dstWild.equals("0.0.0.0")?" host "+r.dstNet:" "+r.dstNet+" "+r.dstWild)):"")
                .append(r.port>=0?" "+r.portOp+" "+r.port:"")
                .append(r.established?" established":"").append(r.log?" log":"")
                .append("\n");}
        for(String[] e:d.dhcpExcluded)b.append("ip dhcp excluded-address ").append(e[0]).append(" ").append(e[1]).append("\n");
        for(DhcpPool pool:d.dhcpPools.values()){b.append("ip dhcp pool ").append(pool.name).append("\n");
            if(pool.net.length()>0)b.append(" network ").append(pool.net).append(" ").append(pool.mask).append("\n");
            if(pool.gateway.length()>0)b.append(" default-router ").append(pool.gateway).append("\n");
            if(pool.dns.length()>0)b.append(" dns-server ").append(pool.dns).append("\n");b.append("!\n");}
        for(NatCfg n:d.natCfgs){
            if(n.insideLocal.length()>0)b.append("ip nat inside source static ").append(n.insideLocal).append(" ").append(n.insideGlobal).append("\n");
            else b.append("ip nat inside source list ").append(n.acl).append(" interface ").append(n.iface)
                .append(n.overload?" overload":"").append("\n");}
        if(d.gateway.length()>0&&d.type==DevType.SWITCH)
            b.append("ip default-gateway ").append(d.gateway).append("\n");
        if(d.linePassword.length()>0)b.append("line con 0\n password ")
            .append(d.servicePwEnc?"7 "+type7(d.linePassword):d.linePassword)
            .append("\n login\n!\n");
        b.append("end");return b.toString();
    }
    // enable secret is always shown hashed (type 5 style), never plaintext
    static String md5Hash(String v){
        try{java.security.MessageDigest md=java.security.MessageDigest.getInstance("MD5");
            byte[] h=md.digest(("yutracer$"+v).getBytes("UTF-8"));
            StringBuilder b=new StringBuilder("$1$yutracer$");
            String chars="./0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz";
            for(byte x:h)b.append(chars.charAt((x&255)%64));
            return b.toString();}catch(Exception e){return "$1$********";}}
    // type-7 style obfuscation for service password-encryption display
    static String type7(String v){
        StringBuilder b=new StringBuilder("07");
        for(int i=0;i<v.length();i++)
            b.append(String.format("%02X",(v.charAt(i)^0x5A)&255));
        return b.toString();}
    boolean aclIsExtended(String name){
        try{int n=Integer.parseInt(name);
            return (n>=100&&n<=199)||(n>=2000&&n<=2699);}catch(Exception e){}
        return "extended".equals(d.aclTypes.get(name));}
    String showPortSecurity(){
        if(d.type!=DevType.SWITCH)return "% 只有交换机有 port-security";
        StringBuilder b=new StringBuilder("Secure Port  MaxSecureAddr  CurrentAddr  SecurityViolation  Security Action\n");
        boolean any=false;
        for(Iface f:d.ifaces)if(f.psOn){any=true;
            b.append(String.format("%-13s%-15d%-13d%-19s%s\n",shortIf(f.name),f.psMax,0,0,f.psViolation));}
        if(!any)b.append("（没有接口启用 port-security：switchport port-security）\n");
        return b.toString().trim();}
    String showEtherchannel(){
        if(d.type!=DevType.SWITCH)return "% 只有交换机有 EtherChannel";
        StringBuilder b=new StringBuilder("Group  Port-channel  Protocol    Ports\n------+-------------+-----------+-----------------------------------------------\n");
        java.util.TreeMap<Integer,ArrayList<String>> g=new java.util.TreeMap<Integer,ArrayList<String>>();
        for(Iface f:d.ifaces)if(f.channelGroup>0){
            if(!g.containsKey(f.channelGroup))g.put(f.channelGroup,new ArrayList<String>());
            g.get(f.channelGroup).add(shortIf(f.name)+"("+f.channelMode+")");}
        for(Map.Entry<Integer,ArrayList<String>> e:g.entrySet())
            b.append(String.format("%-7d%-14s%-12s%s\n",e.getKey(),"Po"+e.getKey(),"-",join(e.getValue())));
        if(g.isEmpty())b.append("（没有 channel-group：channel-group <组> mode active）\n");
        return b.toString().trim();}
    String showNameif(){
        if(d.type!=DevType.ASA)return "% nameif 只在 ASA 上可用";
        StringBuilder b=new StringBuilder("Interface                Name               Security\n");
        for(Iface f:d.ifaces)b.append(String.format("%-25s%-19s%d\n",f.name,
            f.nameif.length()>0?f.nameif:"-",f.securityLevel));
        return b.toString().trim();}
    String showVlan(){
        StringBuilder b=new StringBuilder("VLAN Name                             Status    Ports\n---- -------------------------------- --------- -------------------------------\n");
        for(Map.Entry<Integer,String> e:d.vlans.entrySet()){
            b.append(String.format("%-4d %-32s active    ",e.getKey(),e.getValue()));
            ArrayList<String> ports=new ArrayList<String>();
            for(Iface f:d.ifaces)if(!f.routed&&!f.name.startsWith("Vlan")
                &&!"trunk".equals(f.swMode)&&f.accessVlan==e.getKey())
                ports.add(shortIf(f.name));
            b.append(join(ports)).append("\n");}
        for(Iface f:d.ifaces)if(!f.routed&&!f.name.startsWith("Vlan")
            &&!"trunk".equals(f.swMode)&&!d.vlans.containsKey(f.accessVlan))
            b.append("（inactive: ").append(shortIf(f.name)).append(" -> VLAN ")
             .append(f.accessVlan).append(" 不存在，端口不转发）\n");
        return b.toString().trim();
    }
    static String shortIf(String n){return n.replace("GigabitEthernet","Gi").replace("FastEthernet","Fa").replace("Serial","Se");}
    String showMac(){
        if(d.type!=DevType.SWITCH)return "% 只有交换机有 MAC 地址表";
        StringBuilder b=new StringBuilder("          Mac Address Table\n-------------------------------------------\nVlan    Mac Address       Type        Ports\n----    -----------       --------    -----\n");
        for(String[] r:eng.macTable(d))b.append(String.format("%-7s %-17s %-11s %s\n",r[0],r[1],r[2],shortIf(r[3])));
        if(eng.macTable(d).isEmpty())b.append("（暂无表项，连线并开启端口后学习）\n");
        return b.toString().trim();
    }
    String showArp(){
        StringBuilder b=new StringBuilder("Protocol  Address          Age (min)  Hardware Addr   Type   Interface\n");
        for(String[] r:eng.arpTable(d))b.append(String.format("Internet  %-16s -          %-15s ARPA   %s\n",r[0],r[1],shortIf(r[2])));
        return b.toString().trim();
    }
    String showRoute(){return showRoute(null,null);}
    String showRoute(String filter,String filterMask){
        StringBuilder b=new StringBuilder();
        b.append("Codes: L - local, C - connected, S - static, R - RIP, M - mobile, B - BGP\n");
        b.append("       D - EIGRP, EX - EIGRP external, O - OSPF, IA - OSPF inter area\n");
        b.append("       N1 - OSPF NSSA external type 1, N2 - OSPF NSSA external type 2\n");
        b.append("       E1 - OSPF external type 1, E2 - OSPF external type 2\n");
        b.append("       i - IS-IS, su - IS-IS summary, L1 - IS-IS level-1, L2 - IS-IS level-2\n");
        b.append("       ia - IS-IS inter area, * - candidate default, U - per-user static route\n");
        b.append("       o - ODR, P - periodic downloaded static route, H - NHRP, l - LISP\n");
        b.append("       a - application route\n");
        b.append("       + - replicated route, % - next hop override\n\n");
        ArrayList<RouteEntry> rs=eng.routes(d);
        if(filter!=null){
            String f=filter.toLowerCase();
            ArrayList<RouteEntry> kept=new ArrayList<RouteEntry>();
            if(f.equals("static")||f.equals("rip")||f.equals("ospf")
                ||f.equals("connected")||f.equals("eigrp")){
                String code=f.equals("static")?"S":f.equals("rip")?"R"
                    :f.equals("ospf")?"O":f.equals("eigrp")?"D":"C";
                for(RouteEntry r:rs)if(r.code.equals(code))kept.add(r);
            }else if(Ip.valid(filter)){
                for(RouteEntry r:rs){
                    boolean hit=filterMask!=null&&Ip.valid(filterMask)
                        ?(r.net.equals(Ip.network(filter,filterMask))&&r.mask.equals(filterMask))
                        :(Ip.inSubnet(filter,r.net,r.mask));
                    if(hit)kept.add(r);}
                // exact prefix match wins over covering routes
                ArrayList<RouteEntry> exact=new ArrayList<RouteEntry>();
                for(RouteEntry r:kept)if(r.net.equals(filter))exact.add(r);
                if(!exact.isEmpty())kept=exact;
            }
            rs=kept;
            if(rs.isEmpty())b.append("% Network not in table\n");
        }
        Collections.sort(rs,new Comparator<RouteEntry>(){public int compare(RouteEntry x,RouteEntry y){
            long a=Ip.parse(x.net),c=Ip.parse(y.net);return a<c?-1:(a>c?1:0);}});
        String gw=null;
        for(RouteEntry r:rs)if(r.net.equals("0.0.0.0")&&r.nextHop.length()>0)gw=r.nextHop;
        b.append(gw!=null?("Gateway of last resort is "+gw+" to network 0.0.0.0\n\n")
                          :"Gateway of last resort is not set\n\n");
        if(rs.isEmpty())b.append("（无路由，接口配置 IP 并 no shutdown 后出现直连路由）\n");
        // D7: configured-but-not-installed static routes stay visible
        for(RouteCfg rc:d.staticRoutes){
            Engine.StaticState st=eng.staticRouteState(d,rc);
            if(st.installed)continue;
            if(filter!=null&&Ip.valid(filter)
                &&!Ip.inSubnet(filter,rc.net,rc.mask))continue;
            b.append(String.format("S   %s/%d is inactive（未装表：%s）\n",
                rc.net,Ip.prefixLen(rc.mask),st.detail));}
        for(RouteEntry r:rs){
            String code=r.net.equals("0.0.0.0")?"S*":r.code;
            b.append(String.format("%-3s  %s/%d",code,r.net,Ip.prefixLen(r.mask)));
            if(r.code.equals("C"))b.append(" is directly connected, ").append(r.iface);
            else b.append(" [").append(r.code.equals("S")?1:(r.code.equals("R")?120:(r.code.equals("D")?90:110)))
                .append("/").append(r.code.equals("S")?0:r.metric).append("] via ")
                .append(r.nextHop.length()>0?r.nextHop:r.iface)
                .append(r.nextHop.length()>0&&r.iface.length()>0?", "+r.iface:"");
            b.append("\n");}
        return b.toString().trim();
    }
    String showIpIntBrief(){
        StringBuilder b=new StringBuilder(String.format("%-24s %-16s %-6s %-22s %s\n","Interface","IP-Address","OK?","Method","Status/Protocol"));
        for(Iface f:d.ifaces){
            Link l=p.linkOf(d.id,f.parent.length()>0?f.parent:f.name);
            String st=!f.up?"administratively down/down"
                :(eng.ifaceUpEff(d,f)?"up/up"
                    :(l==null&&f.parent.length()==0
                        &&!f.name.startsWith("Loopback")
                        ?"down/down（未连线）":"down/down"));
            if(f.name.startsWith("Vlan"))st=!f.up?"administratively down/down"
                :(eng.sviActive(d,f)?"up/up":"down/down");
            b.append(String.format("%-24s %-16s %-6s %-22s %s\n",f.name,f.hasIp()?f.ip:"unassigned","YES","manual",st));}
        return b.toString().trim();
    }
    String showDhcpBinding(){
        StringBuilder b=new StringBuilder("IP address        Client-ID/              Lease expiration        Type\n                  Hardware address\n");
        if(d.dhcpBindings.isEmpty())b.append("（暂无租约，PC 选择 DHCP 获取后出现）\n");
        for(Map.Entry<String,String> e:d.dhcpBindings.entrySet())
            b.append(String.format("%-17s %-24s %-22s Automatic\n",e.getValue(),e.getKey(),"--"));
        return b.toString().trim();
    }
    String showNat(){
        StringBuilder b=new StringBuilder();
        for(NatCfg n:d.natCfgs){
            if(n.insideLocal.length()>0)b.append("静态 NAT：").append(n.insideLocal).append(" <-> ").append(n.insideGlobal).append("\n");
            else b.append("动态 NAT/PAT：list ").append(n.acl).append(" -> interface ").append(n.iface)
                .append(n.overload?" overload":"").append("\n");}
        if(b.length()==0)b.append("（未配置 NAT）");
        return b.toString().trim();
    }
    String showAcls(){
        StringBuilder b=new StringBuilder();
        for(Map.Entry<String,ArrayList<AclRule>> e:d.acls.entrySet()){
            boolean ext=aclIsExtended(e.getKey());
            b.append(ext?"Extended":"Standard").append(" IP access list ").append(e.getKey()).append("\n");
            ArrayList<AclRule> sorted=new ArrayList<AclRule>(e.getValue());
            Collections.sort(sorted,new Comparator<AclRule>(){
                public int compare(AclRule x,AclRule y){return x.seq-y.seq;}});
            for(AclRule r:sorted){
                b.append("    ").append(r.seq).append(" ").append(r.permit?"permit ":"deny ");
                if(ext)b.append(r.proto).append(" ")
                    .append(r.anySrc?"any":(r.srcWild.equals("0.0.0.0")?"host "+r.srcNet:r.srcNet+" "+r.srcWild))
                    .append(r.anyDst?" any":(r.dstWild.equals("0.0.0.0")?" host "+r.dstNet:" "+r.dstNet+" "+r.dstWild))
                    .append(r.port>=0?" "+r.portOp+" "+r.port:"")
                    .append(r.established?" established":"");
                else b.append(r.anySrc?"any":(r.srcWild.equals("0.0.0.0")?r.srcNet
                    :r.srcNet+", wildcard bits "+r.srcWild));
                b.append("\n");}}
        if(b.length()==0)b.append("（未配置 ACL）");
        return b.toString().trim();
    }
    String showProtocols(){
        StringBuilder b=new StringBuilder();
        if(d.ripOn){b.append("Routing Protocol is \"rip\"\n")
            .append("  Sending updates every 30 seconds, next due in 12 seconds\n")
            .append("  Invalid after 180 seconds, hold down 180, flushed after 240\n")
            .append("  ").append(d.ripAutoSummary?"Automatic network summarization is in effect"
                :"Automatic network summarization is not in effect").append("\n")
            .append("  Routing for Networks:\n");
            for(String n:d.ripNets)b.append("    ").append(n).append("\n");
            if(!d.ripPassive.isEmpty()){b.append("  Passive Interface(s):\n");
                for(String pf:d.ripPassive)b.append("    ").append(pf).append("\n");}
            b.append("  Routing Information Sources:\n");
            for(Engine.Adj ad:eng.routerAdjacency()){
                Device nb=null;Iface myIf=null,nbIf=null;
                if(ad.a==d){nb=ad.b;myIf=ad.aIf;nbIf=ad.bIf;}
                else if(ad.b==d){nb=ad.a;myIf=ad.bIf;nbIf=ad.aIf;}
                else continue;
                if(eng.ripOnIface(d,myIf)&&eng.ripOnIface(nb,nbIf))
                    b.append("    ").append(nbIf.ip).append(" (").append(nb.name).append(")\n");}
            b.append("  Distance: (default is 120)\n");}
        if(d.eigrpOn){b.append("Routing Protocol is \"eigrp ").append(d.eigrpAs).append("\"\n")
            .append("  Routing for Networks:\n");
            for(String[] n:d.eigrpNets)b.append("    ").append(n[0]).append(" ").append(n[1]).append("\n");
            b.append("  Distance: internal 90 external 170\n");}
        if(d.ospfOn){b.append("Routing Protocol is \"ospf ").append(d.ospfPid).append("\"\n")
            .append("  Router ID ").append(routerId(d)).append("\n")
            .append("  Routing for Networks:\n");
            for(OspfNet o:d.ospfNets)b.append("    ").append(o.net).append(" ").append(o.wild).append(" area ").append(o.area).append("\n");
            b.append("  Distance: (default is 110)\n");}
        if(b.length()==0)b.append("（未启用动态路由协议）");
        return b.toString().trim();
    }
}
