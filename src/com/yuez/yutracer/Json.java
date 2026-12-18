package com.yuez.yutracer;
import java.util.*;

class Json {
    static String esc(String s){if(s==null)return "";StringBuilder b=new StringBuilder();
        for(char c:s.toCharArray()){switch(c){case '"':b.append("\\\"");break;case '\\':b.append("\\\\");break;
            case '\n':b.append("\\n");break;case '\r':b.append("\\r");break;case '\t':b.append("\\t");break;
            default:if(c<32)b.append(String.format("\\u%04x",(int)c));else b.append(c);}}return b.toString();}
    static String q(String s){return "\""+esc(s)+"\"";}
    static String write(Object o){
        if(o==null)return "null";
        if(o instanceof String)return q((String)o);
        if(o instanceof Boolean||o instanceof Number)return o.toString();
        if(o instanceof Map){StringBuilder b=new StringBuilder("{");boolean f=true;
            for(Map.Entry<?,?> e:((Map<?,?>)o).entrySet()){
                if(!f)b.append(",");f=false;
                b.append(q(String.valueOf(e.getKey()))).append(":").append(write(e.getValue()));}
            return b.append("}").toString();}
        if(o instanceof List){StringBuilder b=new StringBuilder("[");boolean f=true;
            for(Object v:(List<?>)o){if(!f)b.append(",");f=false;b.append(write(v));}
            return b.append("]").toString();}
        return q(o.toString());}


    // Pretty-print JSON with 2-space indent; returns null when the
    // input is not exactly one JSON value (tool detail sheet, v2.9.9).
    static String pretty(String src){
        if(src==null)return null;
        String s=src.trim();if(s.length()==0)return null;
        StringBuilder out=new StringBuilder();int depth=0;boolean inStr=false,esc=false;
        boolean any=false;
        for(int i=0;i<s.length();i++){char c=s.charAt(i);
            if(inStr){out.append(c);
                if(esc)esc=false;else if(c=='\\')esc=true;
                else if(c=='"')inStr=false;continue;}
            if(c=='"'||c=='{'||c=='['||c=='}'||c==']'||c==','||c==':'){
                any=true;
                if(c=='"'){inStr=true;out.append(c);}
                else if(c=='{'||c=='['){
                    char close=c=='{'?'}':']';int j=i+1;
                    while(j<s.length()&&Character.isWhitespace(s.charAt(j)))j++;
                    if(j<s.length()&&s.charAt(j)==close){out.append(c).append(close);i=j;}
                    else{out.append(c).append('\n');depth++;
                        for(int k=0;k<depth;k++)out.append("  ");}}
                else if(c=='}'||c==']'){depth--;if(depth<0)return null;
                    out.append('\n');for(int k=0;k<depth;k++)out.append("  ");
                    out.append(c);}
                else if(c==','){out.append(c).append('\n');
                    for(int k=0;k<depth;k++)out.append("  ");}
                else out.append(": ");
            }else if(Character.isWhitespace(c)){
                // keep single spaces inside bare literals only
                int n=out.length();
                if(n>0&&out.charAt(n-1)!='\n'&&out.charAt(n-1)!=' '
                    &&i+1<s.length()&&!Character.isWhitespace(s.charAt(i+1))
                    &&"{}[],:".indexOf(s.charAt(i+1))<0)out.append(' ');
            }else{any=true;out.append(c);}
        }
        if(inStr||depth!=0||!any)return null;
        String r=out.toString().trim();
        if(!(r.startsWith("{")||r.startsWith("[")))return null;
        return r;
    }
    // Tool result as display JSON: real JSON stays itself (pretty),
    // plain text is wrapped so the sheet always shows one JSON block.
    static String resultJson(String content,boolean fail){
        String c=content==null?"":content.trim();
        String p=pretty(c);if(p!=null)return p;
        int a=c.indexOf('{'),b=c.lastIndexOf('}');
        if(a>=0&&b>a){p=pretty(c.substring(a,b+1));if(p!=null)return p;}
        return "{\n  \""+(fail?"error":"result")+"\": "+q(c.length()>0?c:"（无返回内容）")+"\n}";
    }
    static String argsJson(String args){
        String a=args==null?"":args.trim();
        if(a.length()==0)return "{}";
        String p=pretty(a);return p!=null?p:resultJson(a,false);
    }

    static String projectToJson(Project p){
        StringBuilder b=new StringBuilder();b.append("{\"app\":\"YuTracer\",\"version\":1,\"name\":").append(q(p.name))
            .append(",\"nextId\":").append(p.nextId).append(",\"showGrid\":").append(p.showGrid).append(",\"devices\":[");
        boolean first=true;
        for(Device d:p.devices){if(!first)b.append(",");first=false;
            b.append("{\"id\":").append(d.id).append(",\"name\":").append(q(d.name)).append(",\"type\":").append(q(d.type.name()))
             .append(",\"x\":").append(d.x).append(",\"y\":").append(d.y)
             .append(",\"gateway\":").append(q(d.gateway)).append(",\"dns\":").append(q(d.dns)).append(",\"pcMode\":").append(q(d.pcMode))
             .append(",\"httpText\":").append(q(d.httpText)).append(",\"httpOn\":").append(d.httpOn).append(",\"dnsOn\":").append(d.dnsOn)
             .append(",\"dhcpServerOn\":").append(d.dhcpServerOn).append(",\"dhcpStart\":").append(q(d.dhcpStart))
             .append(",\"dhcpEnd\":").append(q(d.dhcpEnd)).append(",\"dhcpMask\":").append(q(d.dhcpMask))
             .append(",\"dhcpGateway\":").append(q(d.dhcpGateway)).append(",\"dhcpDns\":").append(q(d.dhcpDns))
             .append(",\"ssid\":").append(q(d.ssid)).append(",\"wifiDhcp\":").append(d.wifiDhcp)
             .append(",\"modelName\":").append(q(d.modelName))
             .append(",\"wifiChannel\":").append(d.wifiChannel)
             .append(",\"wifiSecurity\":").append(q(d.wifiSecurity))
             .append(",\"wifiPassword\":").append(q(d.wifiPassword))
             .append(",\"ipRouting\":").append(d.ipRouting)
             .append(",\"banner\":").append(q(d.banner))
             .append(",\"stpMode\":").append(q(d.stpMode))
             .append(",\"cdpOn\":").append(d.cdpOn)
             .append(",\"ripOn\":").append(d.ripOn).append(",\"ripVersion\":").append(d.ripVersion)
             .append(",\"ospfOn\":").append(d.ospfOn).append(",\"ospfPid\":").append(d.ospfPid)
             .append(",\"ripAutoSummary\":").append(d.ripAutoSummary)
             .append(",\"eigrpOn\":").append(d.eigrpOn).append(",\"eigrpAs\":").append(d.eigrpAs)
             .append(",\"startupConfig\":").append(q(d.startupConfig))
             .append(",\"enableSecret\":").append(q(d.enableSecret))
             .append(",\"linePassword\":").append(q(d.linePassword))
             .append(",\"enablePassword\":").append(q(d.enablePassword))
             .append(",\"servicePwEnc\":").append(d.servicePwEnc)
             .append(",\"defaultName\":").append(q(d.defaultName));
            b.append(",\"ifaces\":[");boolean f2=true;
            for(Iface f:d.ifaces){if(!f2)b.append(",");f2=false;
                b.append("{\"name\":").append(q(f.name)).append(",\"ip\":").append(q(f.ip)).append(",\"mask\":").append(q(f.mask))
                 .append(",\"up\":").append(f.up).append(",\"swMode\":").append(q(f.swMode)).append(",\"accessVlan\":").append(f.accessVlan)
                 .append(",\"dot1q\":").append(f.dot1q).append(",\"parent\":").append(q(f.parent)).append(",\"natRole\":").append(q(f.natRole))
                 .append(",\"aclIn\":").append(q(f.aclIn)).append(",\"aclOut\":").append(q(f.aclOut)).append(",\"desc\":").append(q(f.desc))
                 .append(",\"bandwidth\":").append(q(f.bandwidth)).append(",\"duplex\":").append(q(f.duplex))
                 .append(",\"nativeVlan\":").append(f.nativeVlan).append(",\"helperAddress\":").append(q(f.helperAddress))
                 .append(",\"speed\":").append(q(f.speed)).append(",\"mtu\":").append(f.mtu)
                 .append(",\"routed\":").append(f.routed).append(",\"standbyIp\":").append(q(f.standbyIp))
                 .append(",\"standbyGroup\":").append(f.standbyGroup).append(",\"standbyPriority\":").append(f.standbyPriority)
                 .append(",\"clockRate\":").append(f.clockRate).append(",\"encap\":").append(q(f.encap))
                 .append(",\"nameif\":").append(q(f.nameif)).append(",\"securityLevel\":").append(f.securityLevel)
                 .append(",\"psOn\":").append(f.psOn).append(",\"psMax\":").append(f.psMax)
                 .append(",\"psViolation\":").append(q(f.psViolation))
                 .append(",\"channelGroup\":").append(f.channelGroup)
                 .append(",\"channelMode\":").append(q(f.channelMode))
                 .append(",\"stpPortfast\":").append(f.stpPortfast)
                 .append(",\"trunkAllowed\":[");boolean f3=true;for(Integer v:f.trunkAllowed){if(!f3)b.append(",");f3=false;b.append(v);}b.append("]}");}
            b.append("],\"vlans\":{");f2=true;for(Map.Entry<Integer,String> e:d.vlans.entrySet()){if(!f2)b.append(",");f2=false;b.append(q(""+e.getKey())).append(":").append(q(e.getValue()));}b.append("}");
            b.append(",\"staticRoutes\":[");f2=true;for(RouteCfg r:d.staticRoutes){if(!f2)b.append(",");f2=false;
                b.append("[").append(q(r.net)).append(",").append(q(r.mask)).append(",").append(q(r.nextHop)).append(",").append(q(r.iface)).append("]");}b.append("]");
            b.append(",\"ripNets\":[");f2=true;for(String s:d.ripNets){if(!f2)b.append(",");f2=false;b.append(q(s));}b.append("]");
            b.append(",\"ospfNets\":[");f2=true;for(OspfNet o:d.ospfNets){if(!f2)b.append(",");f2=false;
                b.append("[").append(q(o.net)).append(",").append(q(o.wild)).append(",").append(o.area).append("]");}b.append("]");
            b.append(",\"acls\":{");f2=true;for(Map.Entry<String,ArrayList<AclRule>> e:d.acls.entrySet()){if(!f2)b.append(",");f2=false;
                b.append(q(e.getKey())).append(":[");boolean f3=true;for(AclRule r:e.getValue()){if(!f3)b.append(",");f3=false;
                b.append("{\"seq\":").append(r.seq).append(",\"permit\":").append(r.permit).append(",\"srcNet\":").append(q(r.srcNet))
                 .append(",\"srcWild\":").append(q(r.srcWild)).append(",\"dstNet\":").append(q(r.dstNet)).append(",\"dstWild\":").append(q(r.dstWild))
                 .append(",\"anySrc\":").append(r.anySrc).append(",\"anyDst\":").append(r.anyDst)
                 .append(",\"proto\":").append(q(r.proto)).append(",\"portOp\":").append(q(r.portOp))
                 .append(",\"port\":").append(r.port).append(",\"established\":").append(r.established)
                 .append(",\"log\":").append(r.log).append("}");}b.append("]");}b.append("}");
            b.append(",\"dhcpPools\":{");f2=true;for(Map.Entry<String,DhcpPool> e:d.dhcpPools.entrySet()){if(!f2)b.append(",");f2=false;DhcpPool pp=e.getValue();
                b.append(q(e.getKey())).append(":{\"net\":").append(q(pp.net)).append(",\"mask\":").append(q(pp.mask))
                 .append(",\"gateway\":").append(q(pp.gateway)).append(",\"dns\":").append(q(pp.dns)).append(",\"enabled\":").append(pp.enabled).append("}");}b.append("}");
            b.append(",\"dhcpExcluded\":[");f2=true;for(String[] s:d.dhcpExcluded){if(!f2)b.append(",");f2=false;b.append("[").append(q(s[0])).append(",").append(q(s[1])).append("]");}b.append("]");
            b.append(",\"dhcpBindings\":{");f2=true;for(Map.Entry<String,String> e:d.dhcpBindings.entrySet()){if(!f2)b.append(",");f2=false;b.append(q(e.getKey())).append(":").append(q(e.getValue()));}b.append("}");
            b.append(",\"natCfgs\":[");f2=true;for(NatCfg n:d.natCfgs){if(!f2)b.append(",");f2=false;
                b.append("{\"acl\":").append(q(n.acl)).append(",\"iface\":").append(q(n.iface)).append(",\"poolStart\":").append(q(n.poolStart))
                 .append(",\"poolEnd\":").append(q(n.poolEnd)).append(",\"overload\":").append(n.overload)
                 .append(",\"insideLocal\":").append(q(n.insideLocal)).append(",\"insideGlobal\":").append(q(n.insideGlobal)).append("}");}b.append("]");
            b.append(",\"dnsRecords\":{");f2=true;for(Map.Entry<String,String> e:d.dnsRecords.entrySet()){if(!f2)b.append(",");f2=false;b.append(q(e.getKey())).append(":").append(q(e.getValue()));}b.append("}");
            b.append(",\"mailOn\":").append(d.mailOn).append(",\"ftpOn\":").append(d.ftpOn)
             .append(",\"tftpOn\":").append(d.tftpOn).append(",\"aaaOn\":").append(d.aaaOn)
             .append(",\"mailDomain\":").append(q(d.mailDomain)).append(",\"aaaUser\":").append(q(d.aaaUser))
             .append(",\"aaaPass\":").append(q(d.aaaPass)).append(",\"wifiSsid\":").append(q(d.wifiSsid));
            b.append(",\"ftpFiles\":{");f2=true;for(Map.Entry<String,String> e:d.ftpFiles.entrySet()){if(!f2)b.append(",");f2=false;b.append(q(e.getKey())).append(":").append(q(e.getValue()));}b.append("}");
            b.append(",\"textFiles\":{");f2=true;for(Map.Entry<String,String> e:d.textFiles.entrySet()){if(!f2)b.append(",");f2=false;b.append(q(e.getKey())).append(":").append(q(e.getValue()));}b.append("}");
            b.append(",\"mailBox\":[");f2=true;for(String mm:d.mailBox){if(!f2)b.append(",");f2=false;b.append(q(mm));}b.append("]");
            b.append(",\"ripPassive\":[");f2=true;for(String mm:d.ripPassive){if(!f2)b.append(",");f2=false;b.append(q(mm));}b.append("]");
            b.append(",\"eigrpNets\":[");f2=true;for(String[] e:d.eigrpNets){if(!f2)b.append(",");f2=false;b.append("[").append(q(e[0])).append(",").append(q(e[1])).append("]");}b.append("]");
            b.append(",\"aclTypes\":{");f2=true;for(Map.Entry<String,String> e:d.aclTypes.entrySet()){if(!f2)b.append(",");f2=false;b.append(q(e.getKey())).append(":").append(q(e.getValue()));}b.append("}");
            b.append(",\"logLines\":[");f2=true;for(String mm:d.logLines){if(!f2)b.append(",");f2=false;b.append(q(mm));}b.append("]");
            b.append(",\"arpDeleted\":[");f2=true;for(String mm:d.arpDeleted){if(!f2)b.append(",");f2=false;b.append(q(mm));}b.append("]");
            b.append(",\"arpStatic\":{");f2=true;for(Map.Entry<String,String> e:d.arpStatic.entrySet()){if(!f2)b.append(",");f2=false;b.append(q(e.getKey())).append(":").append(q(e.getValue()));}b.append("}");
            b.append(",\"netConns\":[");f2=true;for(String mm:d.netConns){if(!f2)b.append(",");f2=false;b.append(q(mm));}b.append("]");
            b.append("}");
        }
        b.append("],\"links\":[");first=true;
        for(Link l:p.links){if(!first)b.append(",");first=false;
            b.append("{\"id\":").append(l.id).append(",\"aDev\":").append(l.aDev).append(",\"aIf\":").append(q(l.aIf))
             .append(",\"bDev\":").append(l.bDev).append(",\"bIf\":").append(q(l.bIf)).append(",\"cable\":").append(q(l.cable)).append("}");}
        b.append("],\"notes\":[");first=true;
        for(Note n:p.notes){if(!first)b.append(",");first=false;
            b.append("{\"id\":").append(n.id).append(",\"text\":").append(q(n.text))
             .append(",\"x\":").append(n.x).append(",\"y\":").append(n.y)
             .append(",\"w\":").append(n.w).append(",\"scaleF\":").append(n.scaleF)
             .append("}");}
        b.append("],\"shapes\":[");first=true;
        for(Shape sh:p.shapes){if(!first)b.append(",");first=false;
            b.append("{\"id\":").append(sh.id).append(",\"kind\":").append(q(sh.kind))
             .append(",\"x\":").append(sh.x).append(",\"y\":").append(sh.y)
             .append(",\"x2\":").append(sh.x2).append(",\"y2\":").append(sh.y2).append("}");}
        b.append("],\"pdus\":[");first=true;
        for(PduRecord r:p.pdus){if(!first)b.append(",");first=false;
            b.append("{\"id\":").append(r.id).append(",\"scenario\":").append(r.scenario)
             .append(",\"src\":").append(q(r.src)).append(",\"dst\":").append(q(r.dst))
             .append(",\"proto\":").append(q(r.proto)).append(",\"port\":").append(r.port)
             .append(",\"complex\":").append(r.complex).append(",\"lastStatus\":").append(q(r.lastStatus))
             .append(",\"lastReason\":").append(q(r.lastReason)).append(",\"fireCount\":").append(r.fireCount).append("}");}
        b.append("],\"scenarioCount\":").append(p.scenarioCount)
         .append(",\"curScenario\":").append(p.curScenario);
        b.append("}");return b.toString();
    }

    // ---- minimal JSON parser ----
    static class P{String s;int i;int depth;boolean strict;P(String s){this.s=s==null?"":s;
            if(this.s.length()>4000000)throw new IllegalArgumentException("JSON 过大");}
        void ws(){while(i<s.length()&&s.charAt(i)<=' ')i++;}
        Object val(){ws();if(i>=s.length()){
                if(strict)throw new IllegalArgumentException("JSON 不完整");
                return null;}char c=s.charAt(i);
            if(++depth>64)throw new IllegalArgumentException("JSON 嵌套过深");
            try{return valInner(c);}finally{depth--;}}
        Object valInner(char c){
            if(c=='{'){i++;LinkedHashMap<String,Object> m=new LinkedHashMap<String,Object>();ws();
                if(i<s.length()&&s.charAt(i)=='}'){i++;return m;}
                while(true){ws();Object ko=val();if(!(ko instanceof String))throw new IllegalArgumentException("JSON 对象键必须是字符串");String k=(String)ko;ws();
                    if(i<s.length()&&s.charAt(i)==':')i++;
                    else if(strict)throw new IllegalArgumentException("JSON 对象缺少冒号");
                    Object v=val();m.put(k,v);ws();
                    if(i<s.length()&&s.charAt(i)==','){i++;continue;}
                    if(i<s.length()&&s.charAt(i)=='}'){i++;break;}
                    if(strict)throw new IllegalArgumentException("JSON 对象未闭合");
                    break;}return m;}
            if(c=='['){i++;ArrayList<Object> l=new ArrayList<Object>();ws();
                if(i<s.length()&&s.charAt(i)==']'){i++;return l;}
                while(true){l.add(val());ws();
                    if(i<s.length()&&s.charAt(i)==','){i++;continue;}
                    if(i<s.length()&&s.charAt(i)==']'){i++;break;}
                    if(strict)throw new IllegalArgumentException("JSON 数组未闭合");
                    break;}return l;}
            if(c=='"'){i++;StringBuilder b=new StringBuilder();boolean closed=false;
                while(i<s.length()){char ch=s.charAt(i++);if(ch=='"'){closed=true;break;}
                    if(ch=='\\'&&i<s.length()){char e=s.charAt(i++);
                        if(e=='n')b.append('\n');else if(e=='r')b.append('\r');else if(e=='t')b.append('\t');
                        else if(e=='u'){if(i+4>s.length())throw new IllegalArgumentException("JSON \\u 转义不完整");
                        try{b.append((char)Integer.parseInt(s.substring(i,i+4),16));}
                        catch(NumberFormatException ex){throw new IllegalArgumentException("JSON \\u 转义非法");}i+=4;}
                        else b.append(e);}
                    else b.append(ch);}
                if(strict&&!closed)throw new IllegalArgumentException("JSON 字符串未闭合");
                return b.toString();}
            if(s.startsWith("true",i)){i+=4;return Boolean.TRUE;}
            if(s.startsWith("false",i)){i+=5;return Boolean.FALSE;}
            if(s.startsWith("null",i)){i+=4;return null;}
            int st=i;while(i<s.length()&&"-+0123456789.eE".indexOf(s.charAt(i))>=0)i++;
            try{return Double.parseDouble(s.substring(st,i));}
            catch(Exception e){if(strict)throw new IllegalArgumentException("JSON 值无效");
                return null;}}}
    @SuppressWarnings("unchecked") static Map<String,Object> map(Object o){return o instanceof Map?(Map<String,Object>)o:new LinkedHashMap<String,Object>();}
    @SuppressWarnings("unchecked") static List<Object> list(Object o){return o instanceof List?(List<Object>)o:new ArrayList<Object>();}
    static String str(Map<String,Object> m,String k){Object o=m.get(k);
        return o==null||o instanceof Map||o instanceof List?"":o.toString();}
    static boolean bool(Map<String,Object> m,String k,boolean def){Object o=m.get(k);return o instanceof Boolean?(Boolean)o:def;}
    static int num(Map<String,Object> m,String k,int def){Object o=m.get(k);
        if(!(o instanceof Number))return def;double v=((Number)o).doubleValue();
        if(Double.isNaN(v)||Double.isInfinite(v))return def;
        return (int)Math.max(-1000000,Math.min(1000000,v));}
    static float fnum(Map<String,Object> m,String k,float def){Object o=m.get(k);
        if(!(o instanceof Number))return def;double v=((Number)o).doubleValue();
        return Double.isNaN(v)||Double.isInfinite(v)?def:(float)v;}
    static List<Object> reqList(Map<String,Object> m,String k,int cap){
        Object o=m.get(k);if(o==null)return new ArrayList<Object>();
        if(!(o instanceof List))throw new IllegalArgumentException("项目文件字段 "+k+" 必须是数组");
        List<Object> l=list(o);
        if(l.size()>cap)throw new IllegalArgumentException("项目文件字段 "+k+" 条目过多（>"+cap+"）");
        return l;}

    static Project projectFromJson(String json){
        Object root=new P(json).val();
        if(!(root instanceof Map))throw new IllegalArgumentException("项目文件不是有效的 YuTracer JSON");
        Map<String,Object> m=map(root);
        Project p=new Project();p.name=str(m,"name");if(p.name.length()==0)p.name="导入项目";
        p.nextId=num(m,"nextId",1);p.showGrid=bool(m,"showGrid",true);
        java.util.HashSet<Integer> devIds=new java.util.HashSet<Integer>();
        java.util.HashSet<String> devNames=new java.util.HashSet<String>();
        for(Object o:reqList(m,"devices",500)){
            if(!(o instanceof Map))throw new IllegalArgumentException("项目文件设备条目无效");
            Map<String,Object> dm=map(o);
            DevType t;try{t=DevType.valueOf(str(dm,"type"));}
            catch(Exception e){throw new IllegalArgumentException("项目文件设备类型无效："+str(dm,"type"));}
            int devId=num(dm,"id",p.nextId);
            String devName=str(dm,"name").trim();
            if(devId<=0||!devIds.add(devId))
                throw new IllegalArgumentException("项目文件设备 id 重复或无效");
            if(devName.length()==0||!devNames.add(devName.toLowerCase()))
                throw new IllegalArgumentException("项目文件设备名为空或重复："+devName);
            Device d=new Device(devId,devName,t,fnum(dm,"x",200),fnum(dm,"y",200));
            d.gateway=str(dm,"gateway");d.dns=str(dm,"dns");d.pcMode=str(dm,"pcMode");if(d.pcMode.length()==0)d.pcMode="static";
            d.httpText=str(dm,"httpText");d.httpOn=bool(dm,"httpOn",true);d.dnsOn=bool(dm,"dnsOn",true);
            d.dhcpServerOn=bool(dm,"dhcpServerOn",false);d.dhcpStart=str(dm,"dhcpStart");d.dhcpEnd=str(dm,"dhcpEnd");
            d.dhcpMask=str(dm,"dhcpMask");d.dhcpGateway=str(dm,"dhcpGateway");d.dhcpDns=str(dm,"dhcpDns");
            d.ssid=str(dm,"ssid");d.wifiDhcp=bool(dm,"wifiDhcp",true);d.modelName=str(dm,"modelName");
            d.wifiChannel=num(dm,"wifiChannel",6);
            {String ws=str(dm,"wifiSecurity");if(ws.length()>0)d.wifiSecurity=ws;}
            {String wp=str(dm,"wifiPassword");if(wp.length()>0)d.wifiPassword=wp;}
            d.ipRouting=bool(dm,"ipRouting",false);d.banner=str(dm,"banner");
            {String sm=str(dm,"stpMode");if(sm.length()>0)d.stpMode=sm;}
            d.cdpOn=bool(dm,"cdpOn",true);
            d.ripOn=bool(dm,"ripOn",false);d.ripVersion=num(dm,"ripVersion",2);
            d.ospfOn=bool(dm,"ospfOn",false);d.ospfPid=num(dm,"ospfPid",1);
            d.ripAutoSummary=bool(dm,"ripAutoSummary",true);
            d.eigrpOn=bool(dm,"eigrpOn",false);d.eigrpAs=num(dm,"eigrpAs",0);
            d.startupConfig=str(dm,"startupConfig");d.enableSecret=str(dm,"enableSecret");
            d.linePassword=str(dm,"linePassword");
            d.enablePassword=str(dm,"enablePassword");
            d.servicePwEnc=bool(dm,"servicePwEnc",false);
            d.defaultName=str(dm,"defaultName");if(d.defaultName.length()==0)d.defaultName=d.name;
            if(dm.containsKey("ifaces")){d.ifaces.clear();
                for(Object io:list(dm.get("ifaces"))){Map<String,Object> im=map(io);Iface f=new Iface(str(im,"name"));
                    f.ip=str(im,"ip");f.mask=str(im,"mask");f.up=bool(im,"up",true);f.swMode=str(im,"swMode");
                    f.accessVlan=num(im,"accessVlan",1);f.dot1q=num(im,"dot1q",0);f.parent=str(im,"parent");
                    f.natRole=str(im,"natRole");f.aclIn=str(im,"aclIn");f.aclOut=str(im,"aclOut");f.desc=str(im,"desc");
                    f.bandwidth=str(im,"bandwidth");if(f.bandwidth.length()==0)f.bandwidth="Auto";
                    f.duplex=str(im,"duplex");if(f.duplex.length()==0)f.duplex="Auto";
                    f.nativeVlan=num(im,"nativeVlan",1);f.helperAddress=str(im,"helperAddress");
                    f.speed=str(im,"speed");if(f.speed.length()==0)f.speed="Auto";
                    f.mtu=num(im,"mtu",1500);f.routed=bool(im,"routed",false);
                    f.standbyIp=str(im,"standbyIp");f.standbyGroup=num(im,"standbyGroup",0);
                    f.standbyPriority=num(im,"standbyPriority",100);
                    f.clockRate=num(im,"clockRate",0);f.encap=str(im,"encap");
                    f.nameif=str(im,"nameif");f.securityLevel=num(im,"securityLevel",-1);
                    f.psOn=bool(im,"psOn",false);f.psMax=num(im,"psMax",1);
                    {String pv=str(im,"psViolation");if(pv.length()>0)f.psViolation=pv;}
                    f.channelGroup=num(im,"channelGroup",0);f.channelMode=str(im,"channelMode");
                    f.stpPortfast=bool(im,"stpPortfast",false);
                    for(Object v:list(im.get("trunkAllowed")))if(v instanceof Number)f.trunkAllowed.add(((Number)v).intValue());
                    if(f.name.trim().length()==0)
                        throw new IllegalArgumentException("项目文件接口名为空");
                    if(f.parent.equalsIgnoreCase(f.name))
                        throw new IllegalArgumentException("项目文件接口 parent 自环："+f.name);
                    if(f.ip.length()>0&&!Ip.valid(f.ip))
                        throw new IllegalArgumentException("项目文件接口 IP 无效："+f.name+" "+f.ip);
                    if(f.mask.length()>0&&!Ip.validMask(f.mask))
                        throw new IllegalArgumentException("项目文件接口掩码无效："+f.name+" "+f.mask);
                    for(Iface ex:d.ifaces)if(ex.name.equalsIgnoreCase(f.name))
                        throw new IllegalArgumentException("项目文件接口名重复："+d.name+" "+f.name);
                    d.ifaces.add(f);}
                // parent must exist and be acyclic
                for(Iface f:d.ifaces){
                    java.util.HashSet<String> seen=new java.util.HashSet<String>();
                    Iface cur=f;
                    while(cur.parent.length()>0){
                        if(!seen.add(cur.name.toLowerCase()))
                            throw new IllegalArgumentException("项目文件接口 parent 成环："+f.name);
                        Iface par=d.iface(cur.parent);
                        if(par==null)throw new IllegalArgumentException(
                            "项目文件接口 parent 不存在："+f.name+" -> "+cur.parent);
                        cur=par;}}}
            d.vlans.clear();for(Map.Entry<String,Object> e:map(dm.get("vlans")).entrySet()){
                try{d.vlans.put(Integer.parseInt(e.getKey()),e.getValue().toString());}catch(Exception ex){}}
            for(Object ro:list(dm.get("staticRoutes"))){List<Object> r=list(ro);if(r.size()>=4)
                d.staticRoutes.add(new RouteCfg(r.get(0).toString(),r.get(1).toString(),r.get(2).toString(),r.get(3).toString()));}
            for(Object s:list(dm.get("ripNets")))d.ripNets.add(s.toString());
            for(Object oo:list(dm.get("ospfNets"))){List<Object> r=list(oo);
                if(r.size()>=3&&r.get(0)!=null&&r.get(1)!=null&&r.get(2) instanceof Number)
                d.ospfNets.add(new OspfNet(r.get(0).toString(),r.get(1).toString(),((Number)r.get(2)).intValue()));}
            d.acls.clear();for(Map.Entry<String,Object> e:map(dm.get("acls")).entrySet()){
                ArrayList<AclRule> rules=new ArrayList<AclRule>();
                for(Object ro:list(e.getValue())){Map<String,Object> rm=map(ro);AclRule r=new AclRule(num(rm,"seq",10),bool(rm,"permit",true));
                    r.srcNet=str(rm,"srcNet");r.srcWild=str(rm,"srcWild");r.dstNet=str(rm,"dstNet");r.dstWild=str(rm,"dstWild");
                    r.anySrc=bool(rm,"anySrc",false);r.anyDst=bool(rm,"anyDst",false);
                    r.proto=str(rm,"proto");if(r.proto.length()==0)r.proto="ip";
                    r.portOp=str(rm,"portOp");r.port=num(rm,"port",-1);
                    r.established=bool(rm,"established",false);r.log=bool(rm,"log",false);
                    rules.add(r);}
                d.acls.put(e.getKey(),rules);}
            d.dhcpPools.clear();for(Map.Entry<String,Object> e:map(dm.get("dhcpPools")).entrySet()){
                Map<String,Object> pm=map(e.getValue());DhcpPool pp=new DhcpPool(e.getKey());
                pp.net=str(pm,"net");pp.mask=str(pm,"mask");pp.gateway=str(pm,"gateway");pp.dns=str(pm,"dns");
                pp.enabled=bool(pm,"enabled",true);d.dhcpPools.put(e.getKey(),pp);}
            for(Object eo:list(dm.get("dhcpExcluded"))){List<Object> r=list(eo);if(r.size()>=2)
                d.dhcpExcluded.add(new String[]{r.get(0).toString(),r.get(1).toString()});}
            for(Map.Entry<String,Object> e:map(dm.get("dhcpBindings")).entrySet())d.dhcpBindings.put(e.getKey(),e.getValue().toString());
            d.natCfgs.clear();for(Object no:list(dm.get("natCfgs"))){Map<String,Object> nm=map(no);NatCfg n=new NatCfg();
                n.acl=str(nm,"acl");n.iface=str(nm,"iface");n.poolStart=str(nm,"poolStart");n.poolEnd=str(nm,"poolEnd");
                n.overload=bool(nm,"overload",false);n.insideLocal=str(nm,"insideLocal");n.insideGlobal=str(nm,"insideGlobal");
                d.natCfgs.add(n);}
            for(Map.Entry<String,Object> e:map(dm.get("dnsRecords")).entrySet())d.dnsRecords.put(e.getKey(),e.getValue().toString());
            d.mailOn=bool(dm,"mailOn",false);d.ftpOn=bool(dm,"ftpOn",false);
            d.tftpOn=bool(dm,"tftpOn",false);d.aaaOn=bool(dm,"aaaOn",false);
            if(str(dm,"mailDomain").length()>0)d.mailDomain=str(dm,"mailDomain");
            if(str(dm,"aaaUser").length()>0)d.aaaUser=str(dm,"aaaUser");
            if(str(dm,"aaaPass").length()>0)d.aaaPass=str(dm,"aaaPass");
            d.wifiSsid=str(dm,"wifiSsid");
            if(dm.containsKey("ftpFiles")){d.ftpFiles.clear();
                for(Map.Entry<String,Object> e:map(dm.get("ftpFiles")).entrySet())d.ftpFiles.put(e.getKey(),e.getValue().toString());}
            for(Map.Entry<String,Object> e:map(dm.get("textFiles")).entrySet())d.textFiles.put(e.getKey(),e.getValue().toString());
            for(Object mm:list(dm.get("mailBox")))d.mailBox.add(mm.toString());
            for(Object mm:list(dm.get("ripPassive")))d.ripPassive.add(mm.toString());
            for(Object eo:list(dm.get("eigrpNets"))){List<Object> r=list(eo);if(r.size()>=2)
                d.eigrpNets.add(new String[]{r.get(0).toString(),r.get(1).toString()});}
            for(Map.Entry<String,Object> e:map(dm.get("aclTypes")).entrySet())d.aclTypes.put(e.getKey(),e.getValue().toString());
            for(Object mm:list(dm.get("logLines")))d.logLines.add(mm.toString());
            for(Object mm:list(dm.get("arpDeleted")))d.arpDeleted.add(mm.toString());
            for(Map.Entry<String,Object> e:map(dm.get("arpStatic")).entrySet())d.arpStatic.put(e.getKey(),e.getValue().toString());
            for(Object mm:list(dm.get("netConns")))d.netConns.add(mm.toString());
            if(d.type==DevType.SWITCH){ // 2960-24TT: old saves had 8 FE, top up to 24 FE + 2 GE
                for(int i=1;i<=24;i++)if(d.iface("FastEthernet0/"+i)==null)
                    d.ifaces.add(Math.min(i-1,d.ifaces.size()),new Iface("FastEthernet0/"+i));
                for(int i=1;i<=2;i++)if(d.iface("GigabitEthernet0/"+i)==null)
                    d.ifaces.add(new Iface("GigabitEthernet0/"+i));}
            p.devices.add(d);if(d.id>=p.nextId)p.nextId=d.id+1;
        }
        for(Object o:reqList(m,"links",2000)){
            if(!(o instanceof Map))throw new IllegalArgumentException("项目文件连线条目无效");
            Map<String,Object> lm=map(o);
            Link l=new Link(num(lm,"id",p.nextId),num(lm,"aDev",0),str(lm,"aIf"),num(lm,"bDev",0),str(lm,"bIf"),str(lm,"cable"));
            if(l.cable.length()==0)l.cable="straight";
            Device la=p.dev(l.aDev),lb=p.dev(l.bDev);
            if(la==null||lb==null||la==lb)
                throw new IllegalArgumentException("项目文件连线端点设备无效");
            if(la.iface(l.aIf)==null||lb.iface(l.bIf)==null)
                throw new IllegalArgumentException("项目文件连线端点接口不存在");
            if(p.linkOf(l.aDev,l.aIf)!=null||p.linkOf(l.bDev,l.bIf)!=null)
                throw new IllegalArgumentException("项目文件连线端口重复占用");
            p.links.add(l);if(l.id>=p.nextId)p.nextId=l.id+1;}
        for(Object o:reqList(m,"notes",500)){Map<String,Object> nm=map(o);
            Note n=new Note(num(nm,"id",p.nextId++),str(nm,"text"),fnum(nm,"x",200),fnum(nm,"y",200));
            n.w=Math.max(84,Math.min(280,fnum(nm,"w",112)));
            n.scaleF=Math.max(0.75f,Math.min(1.8f,fnum(nm,"scaleF",1)));
            p.notes.add(n);if(n.id>=p.nextId)p.nextId=n.id+1;}
        // v1.3 fields; absent in old saves -> defaults keep old projects opening
        for(Object o:reqList(m,"shapes",1000)){Map<String,Object> sm=map(o);
            Shape sh=new Shape(num(sm,"id",p.nextId++),str(sm,"kind"),
                fnum(sm,"x",0),fnum(sm,"y",0),fnum(sm,"x2",0),fnum(sm,"y2",0));
            if(sh.kind.length()==0)sh.kind="rect";
            p.shapes.add(sh);if(sh.id>=p.nextId)p.nextId=sh.id+1;}
        for(Object o:reqList(m,"pdus",200)){Map<String,Object> pm=map(o);
            PduRecord r=new PduRecord(num(pm,"id",p.nextId++));
            r.scenario=num(pm,"scenario",0);r.src=str(pm,"src");r.dst=str(pm,"dst");
            r.proto=str(pm,"proto");if(r.proto.length()==0)r.proto="ICMP";
            r.port=num(pm,"port",0);r.complex=bool(pm,"complex",false);
            r.lastStatus=str(pm,"lastStatus");if(r.lastStatus.length()==0)r.lastStatus="未发送";
            r.lastReason=str(pm,"lastReason");r.fireCount=num(pm,"fireCount",0);
            p.pdus.add(r);if(r.id>=p.nextId)p.nextId=r.id+1;}
        p.scenarioCount=Math.max(1,num(m,"scenarioCount",1));
        p.curScenario=Math.max(0,Math.min(p.scenarioCount-1,num(m,"curScenario",0)));
        return p;
    }
}
