package com.yuez.yutracer;
import java.util.*;

enum DevType { ROUTER, SWITCH, PC, LAPTOP, SERVER, HUB, WIRELESS, ASA, CLOUD, AP }

class Iface {
    String name; String ip=""; String mask=""; boolean up=true;
    String swMode=""; int accessVlan=1; TreeSet<Integer> trunkAllowed=new TreeSet<Integer>();
    int dot1q=0; String parent=""; String natRole=""; String aclIn=""; String aclOut="";
    String desc=""; String bandwidth="Auto"; String duplex="Auto";
    // v2.8.0 fidelity fields
    int nativeVlan=1; String helperAddress=""; String speed="Auto"; int mtu=1500;
    boolean routed=false; String standbyIp=""; int standbyGroup=0; int standbyPriority=100;
    int clockRate=0; String encap=""; // serial encapsulation ppp/hdlc
    String nameif=""; int securityLevel=-1; // ASA
    boolean psOn=false; int psMax=1; String psViolation="shutdown"; // port-security
    int channelGroup=0; String channelMode=""; boolean stpPortfast=false;
    Iface(String n){name=n;}
    boolean hasIp(){return ip!=null&&ip.length()>0&&mask!=null&&mask.length()>0;}
    Iface copy(){Iface f=new Iface(name);f.ip=ip;f.mask=mask;f.up=up;f.swMode=swMode;f.accessVlan=accessVlan;
        f.trunkAllowed=new TreeSet<Integer>(trunkAllowed);f.dot1q=dot1q;f.parent=parent;f.natRole=natRole;
        f.aclIn=aclIn;f.aclOut=aclOut;f.desc=desc;f.bandwidth=bandwidth;f.duplex=duplex;
        f.nativeVlan=nativeVlan;f.helperAddress=helperAddress;f.speed=speed;f.mtu=mtu;
        f.routed=routed;f.standbyIp=standbyIp;f.standbyGroup=standbyGroup;f.standbyPriority=standbyPriority;
        f.clockRate=clockRate;f.encap=encap;f.nameif=nameif;f.securityLevel=securityLevel;
        f.psOn=psOn;f.psMax=psMax;f.psViolation=psViolation;f.channelGroup=channelGroup;
        f.channelMode=channelMode;f.stpPortfast=stpPortfast;return f;}
}

class RouteCfg { String net,mask,nextHop,iface; RouteCfg(String a,String b,String c,String d){net=a;mask=b;nextHop=c;iface=d;} }
class OspfNet { String net,wild; int area; OspfNet(String a,String b,int c){net=a;wild=b;area=c;} }
class AclRule { int seq; boolean permit; String srcNet,srcWild,dstNet,dstWild; boolean anySrc,anyDst;
    String proto="ip",portOp=""; int port=-1; boolean established=false,log=false;
    AclRule(int s,boolean p){seq=s;permit=p;srcNet="0.0.0.0";srcWild="255.255.255.255";dstNet="0.0.0.0";dstWild="255.255.255.255";} }
class DhcpPool { String name,net,mask,gateway,dns; boolean enabled=true;
    DhcpPool(String n){name=n;net="";mask="";gateway="";dns="";} }
class NatCfg { String acl,iface,poolStart,poolEnd; boolean overload; String insideLocal="",insideGlobal="";
    NatCfg(){acl="";iface="";poolStart="";poolEnd="";} }

class Device {
    int id; String name; DevType type; float x,y;
    ArrayList<Iface> ifaces=new ArrayList<Iface>();
    TreeMap<Integer,String> vlans=new TreeMap<Integer,String>();
    ArrayList<RouteCfg> staticRoutes=new ArrayList<RouteCfg>();
    boolean ripOn=false; ArrayList<String> ripNets=new ArrayList<String>(); int ripVersion=2;
    boolean ripAutoSummary=true; TreeSet<String> ripPassive=new TreeSet<String>();
    boolean eigrpOn=false; int eigrpAs=0; ArrayList<String[]> eigrpNets=new ArrayList<String[]>();
    LinkedHashMap<String,String> aclTypes=new LinkedHashMap<String,String>();
    String startupConfig=""; String enableSecret=""; String linePassword="";
    String enablePassword=""; boolean servicePwEnc=false; String defaultName="";
    ArrayList<String> logLines=new ArrayList<String>();
    TreeSet<String> arpDeleted=new TreeSet<String>();
    LinkedHashMap<String,String> arpStatic=new LinkedHashMap<String,String>();
    ArrayList<String> netConns=new ArrayList<String>();
    boolean ospfOn=false; int ospfPid=1; ArrayList<OspfNet> ospfNets=new ArrayList<OspfNet>();
    LinkedHashMap<String,ArrayList<AclRule>> acls=new LinkedHashMap<String,ArrayList<AclRule>>();
    LinkedHashMap<String,DhcpPool> dhcpPools=new LinkedHashMap<String,DhcpPool>();
    ArrayList<String[]> dhcpExcluded=new ArrayList<String[]>();
    LinkedHashMap<String,String> dhcpBindings=new LinkedHashMap<String,String>(); // mac/devname -> ip
    ArrayList<NatCfg> natCfgs=new ArrayList<NatCfg>();
    // end device
    String gateway="",dns="",pcMode="static"; // static/dhcp
    // server
    String httpText="欢迎来到 YuTracer Web 服务器"; boolean httpOn=true,dnsOn=true,dhcpServerOn=false;
    // v1.6 services (server) + desktop state (end devices)
    boolean mailOn=false,ftpOn=false,tftpOn=false,aaaOn=false;
    String mailDomain="yutracer.local",aaaUser="admin",aaaPass="cisco";
    LinkedHashMap<String,String> ftpFiles=new LinkedHashMap<String,String>();
    ArrayList<String> mailBox=new ArrayList<String>(); // from|subject|body
    LinkedHashMap<String,String> textFiles=new LinkedHashMap<String,String>();
    String wifiSsid=""; // laptop connected SSID
    LinkedHashMap<String,String> dnsRecords=new LinkedHashMap<String,String>();
    String dhcpStart="",dhcpEnd="",dhcpMask="255.255.255.0",dhcpGateway="",dhcpDns="";
    // wireless
    String ssid="YuTracer-WiFi"; boolean wifiDhcp=true;
    int wifiChannel=6; String wifiSecurity="WPA2"; String wifiPassword="12345678";
    boolean ipRouting=false; String banner=""; String stpMode="pvst";
    boolean cdpOn=true;
    String modelName=""; // PT model label (1841/2811/ISR4321...), empty=default by type
    Device(int i,String n,DevType t,float xx,float yy){id=i;name=n;defaultName=n;type=t;x=xx;y=yy;initIfaces();
        if(t==DevType.SERVER){ftpFiles.put("readme.txt","欢迎使用 YuTracer FTP 服务\n");
            ftpFiles.put("config-backup.txt","! 设备配置备份示例\nhostname Server\n");}}
    // model -> interfaces. Model decides ports (1841=2FE, 3560=L3...)
    static String[] modelsFor(DevType t){
        switch(t){
        case ROUTER:return new String[]{"1841","2811","1941","2911","ISR4321"};
        case SWITCH:return new String[]{"2960-24TT","2960","2950-24","3560-24PS","3650-24PS"};
        case PC:return new String[]{"PC-PT"};
        case LAPTOP:return new String[]{"Laptop-PT"};
        case SERVER:return new String[]{"Server-PT"};
        case HUB:return new String[]{"Hub-PT"};
        case WIRELESS:return new String[]{"WRT300N"};
        case ASA:return new String[]{"ASA-5505","ASA-5506-X"};
        case CLOUD:return new String[]{"Cloud-PT"};
        case AP:return new String[]{"AccessPoint-PT","AP-PT"};
        default:return new String[0];}}
    static boolean validModel(DevType t,String m){
        if(m==null||m.length()==0)return true;
        for(String x:modelsFor(t))if(x.equalsIgnoreCase(m))return true;
        return false;}
    boolean isL3Switch(){String m=model();
        return type==DevType.SWITCH&&(m.startsWith("3560")||m.startsWith("3650"));}
    boolean canRoute(){return isRouterLike()||(isL3Switch()&&ipRouting);}
    void applyModel(String m){
        modelName=m;ifaces.clear();initIfaces();}
    void initIfaces(){
        String m=modelName==null?"":modelName;
        if(type==DevType.ROUTER){
            if(m.equals("2911")){addIf("GigabitEthernet0/0",false);addIf("GigabitEthernet0/1",false);addIf("GigabitEthernet0/2",false);}
            else if(m.equals("ISR4321")||m.equals("1941")){addIf("GigabitEthernet0/0",false);addIf("GigabitEthernet0/1",false);}
            else if(m.equals("1841")){addIf("FastEthernet0/0",false);addIf("FastEthernet0/1",false);}
            else{addIf("GigabitEthernet0/0",false);addIf("GigabitEthernet0/1",false);
                addIf("GigabitEthernet0/2",false);addIf("FastEthernet0/0",false);
                addIf("FastEthernet0/1",false);} // 2811 default (expanded)
            addIf("Serial0/0/0",false);addIf("Serial0/0/1",false);}
        else if(type==DevType.SWITCH){for(int i=1;i<=24;i++)addIf("FastEthernet0/"+i,true);addIf("GigabitEthernet0/1",true);addIf("GigabitEthernet0/2",true);
            Iface v=new Iface("Vlan1");v.up=true;ifaces.add(v);vlans.put(1,"default");}
        else if(type==DevType.HUB){for(int i=1;i<=6;i++)addIf("FastEthernet0/"+i,true);}
        else if(type==DevType.ASA){
            Iface o=new Iface("GigabitEthernet0/0");o.up=false;o.nameif="outside";o.securityLevel=0;o.natRole="outside";ifaces.add(o);
            Iface in=new Iface("GigabitEthernet0/1");in.up=false;in.nameif="inside";in.securityLevel=100;in.natRole="inside";ifaces.add(in);
            addIf("GigabitEthernet0/2",false);}
        else if(type==DevType.CLOUD){for(int i=0;i<=3;i++)addIf("Ethernet"+i,true);
            addIf("Serial0",true);addIf("Serial1",true);}
        else if(type==DevType.AP){addIf("FastEthernet0",true);
            Iface r=new Iface("Dot11Radio0");r.up=true;ifaces.add(r);ssid="YuTracer-AP";}
        else if(type==DevType.WIRELESS){Iface lan=new Iface("LAN");lan.ip="192.168.1.1";lan.mask="255.255.255.0";lan.up=true;lan.natRole="inside";ifaces.add(lan);
            Iface wan=new Iface("WAN");wan.up=true;wan.natRole="outside";ifaces.add(wan);
            DhcpPool p=new DhcpPool("LAN");p.net="192.168.1.0";p.mask="255.255.255.0";p.gateway="192.168.1.1";p.dns="192.168.1.1";dhcpPools.put("LAN",p);
            NatCfg nc=new NatCfg();nc.acl="1";nc.iface="WAN";nc.overload=true;natCfgs.add(nc);
            ArrayList<AclRule> rules=new ArrayList<AclRule>();AclRule r=new AclRule(10,true);r.anySrc=true;rules.add(r);acls.put("1",rules);}
        else if(type==DevType.LAPTOP){addIf("FastEthernet0",true);addIf("Wireless0",true);}
        else {addIf("FastEthernet0",true);}
    }
    void addIf(String n,boolean up){Iface f=new Iface(n);f.up=up;ifaces.add(f);}
    Iface iface(String n){for(Iface f:ifaces)if(f.name.equalsIgnoreCase(n))return f;return null;}
    Iface firstIpIface(){for(Iface f:ifaces)if(f.hasIp()&&f.up)return f;return null;}
    String mac(){return String.format("00:1A:2B:%02X:%02X:%02X",(id>>8)&255,id&255,0x10);}
    String model(){if(modelName!=null&&modelName.length()>0)return modelName;
        switch(type){case ROUTER:return "2811";case SWITCH:return "2960-24TT";
        case PC:return "PC-PT";case LAPTOP:return "Laptop-PT";case SERVER:return "Server-PT";
        case HUB:return "Hub-PT";case ASA:return "ASA-5505";
        case CLOUD:return "Cloud-PT";case AP:return "AccessPoint-PT";
        default:return "WRT300N";}}
    boolean isRouterLike(){return type==DevType.ROUTER||type==DevType.WIRELESS||type==DevType.ASA;}
    boolean isEnd(){return type==DevType.PC||type==DevType.LAPTOP||type==DevType.SERVER;}
    Device copy(int newId,String newName){
        Device d=new Device(newId,newName,type,x+40,y+40);
        d.ifaces.clear();for(Iface f:ifaces)d.ifaces.add(f.copy());
        d.vlans=new TreeMap<Integer,String>(vlans);
        for(RouteCfg r:staticRoutes)d.staticRoutes.add(new RouteCfg(r.net,r.mask,r.nextHop,r.iface));
        d.ripOn=ripOn;d.ripNets=new ArrayList<String>(ripNets);d.ripVersion=ripVersion;
        d.ripAutoSummary=ripAutoSummary;d.ripPassive=new TreeSet<String>(ripPassive);
        d.eigrpOn=eigrpOn;d.eigrpAs=eigrpAs;for(String[] e:eigrpNets)d.eigrpNets.add(new String[]{e[0],e[1]});
        d.aclTypes=new LinkedHashMap<String,String>(aclTypes);
        d.startupConfig=startupConfig;d.enableSecret=enableSecret;d.linePassword=linePassword;
        d.enablePassword=enablePassword;d.servicePwEnc=servicePwEnc;d.defaultName=defaultName;
        d.logLines=new ArrayList<String>(logLines);
        d.arpDeleted=new TreeSet<String>(arpDeleted);
        d.arpStatic=new LinkedHashMap<String,String>(arpStatic);
        d.netConns=new ArrayList<String>(netConns);
        d.ospfOn=ospfOn;d.ospfPid=ospfPid;for(OspfNet o:ospfNets)d.ospfNets.add(new OspfNet(o.net,o.wild,o.area));
        for(Map.Entry<String,ArrayList<AclRule>> e:acls.entrySet()){ArrayList<AclRule> l=new ArrayList<AclRule>();
            for(AclRule r:e.getValue()){AclRule n=new AclRule(r.seq,r.permit);n.srcNet=r.srcNet;n.srcWild=r.srcWild;n.dstNet=r.dstNet;n.dstWild=r.dstWild;n.anySrc=r.anySrc;n.anyDst=r.anyDst;l.add(n);}d.acls.put(e.getKey(),l);}
        for(Map.Entry<String,DhcpPool> e:dhcpPools.entrySet()){DhcpPool p=new DhcpPool(e.getKey());DhcpPool o=e.getValue();p.net=o.net;p.mask=o.mask;p.gateway=o.gateway;p.dns=o.dns;p.enabled=o.enabled;d.dhcpPools.put(e.getKey(),p);}
        for(String[] s:dhcpExcluded)d.dhcpExcluded.add(new String[]{s[0],s[1]});
        d.dhcpBindings=new LinkedHashMap<String,String>(dhcpBindings);
        for(NatCfg n:natCfgs){NatCfg c=new NatCfg();c.acl=n.acl;c.iface=n.iface;c.poolStart=n.poolStart;c.poolEnd=n.poolEnd;c.overload=n.overload;c.insideLocal=n.insideLocal;c.insideGlobal=n.insideGlobal;d.natCfgs.add(c);}
        d.gateway=gateway;d.dns=dns;d.pcMode=pcMode;d.httpText=httpText;d.httpOn=httpOn;d.dnsOn=dnsOn;d.dhcpServerOn=dhcpServerOn;
        d.dnsRecords=new LinkedHashMap<String,String>(dnsRecords);
        d.dhcpStart=dhcpStart;d.dhcpEnd=dhcpEnd;d.dhcpMask=dhcpMask;d.dhcpGateway=dhcpGateway;d.dhcpDns=dhcpDns;
        d.ssid=ssid;d.wifiDhcp=wifiDhcp;d.modelName=modelName;d.wifiChannel=wifiChannel;
        d.wifiSecurity=wifiSecurity;d.wifiPassword=wifiPassword;d.ipRouting=ipRouting;
        d.banner=banner;d.stpMode=stpMode;d.cdpOn=cdpOn;
        d.mailOn=mailOn;d.ftpOn=ftpOn;d.tftpOn=tftpOn;d.aaaOn=aaaOn;
        d.mailDomain=mailDomain;d.aaaUser=aaaUser;d.aaaPass=aaaPass;
        d.ftpFiles=new LinkedHashMap<String,String>(ftpFiles);
        d.mailBox=new ArrayList<String>(mailBox);
        d.textFiles=new LinkedHashMap<String,String>(textFiles);d.wifiSsid=wifiSsid;return d;
    }
}

class Note { int id; String text; float x,y;
    float w=112f, scaleF=1f; // small default; drag corner to resize
    Note(int i,String t,float xx,float yy){id=i;text=t;x=xx;y=yy;}
    int wrapUnits(){return Math.max(10,(int)((w-22)/(7.2f*scaleF)));}
    java.util.ArrayList<String> lines(){return wrap(text,wrapUnits());}
    static java.util.ArrayList<String> wrap(String text){return wrap(text,16);}
    // sticky-note text wrap: CJK counts double width, max 6 lines
    static java.util.ArrayList<String> wrap(String text,int maxUnits){
        java.util.ArrayList<String> out=new java.util.ArrayList<String>();
        for(String para:text.split("\n")){
            String cur="";
            for(int i=0;i<para.length();i++){
                char ch=para.charAt(i);
                int wdt=ch>0x2E7F?2:1,cw=0;
                for(int j=0;j<cur.length();j++)cw+=cur.charAt(j)>0x2E7F?2:1;
                if(cw+wdt>maxUnits&&cur.length()>0){out.add(cur);cur="";}
                cur+=ch;
            }
            out.add(cur);
        }
        if(out.isEmpty())out.add("");
        if(out.size()>6){out=new java.util.ArrayList<String>(out.subList(0,6));
            out.set(5,out.get(5)+"…");}
        return out;
    }
    float height(){return Math.max(40*scaleF,lines().size()*18*scaleF+19*scaleF);}
}

// PT drawing annotation (line / rectangle / ellipse) on the workspace
class Shape { int id; String kind; float x,y,x2,y2;
    Shape(int i,String k,float a,float b,float c,float d){id=i;kind=k;x=a;y=b;x2=c;y2=d;} }

// PT PDU List Window record (zone 10): one PDU in a scenario
class PduRecord { int id; int scenario=0; String src="",dst="",proto="ICMP"; int port=0;
    boolean complex=false; String lastStatus="未发送"; String lastReason=""; int fireCount=0;
    PduRecord(int i){id=i;} }

class Link { int id,aDev,bDev; String aIf,bIf,cable; // straight/cross/fiber
    Link(int i,int a,String ai,int b,String bi,String c){id=i;aDev=a;aIf=ai;bDev=b;bIf=bi;cable=c;} }

class Project {
    String name="未命名项目"; ArrayList<Device> devices=new ArrayList<Device>();
    ArrayList<Link> links=new ArrayList<Link>(); int nextId=1;
    ArrayList<Note> notes=new ArrayList<Note>(); boolean showGrid=true;
    ArrayList<Shape> shapes=new ArrayList<Shape>();
    ArrayList<PduRecord> pdus=new ArrayList<PduRecord>();
    int scenarioCount=1; int curScenario=0;
    Shape shape(int id){for(Shape s:shapes)if(s.id==id)return s;return null;}
    Note note(int id){for(Note n:notes)if(n.id==id)return n;return null;}
    Device dev(int id){for(Device d:devices)if(d.id==id)return d;return null;}
    Device devByName(String n){for(Device d:devices)if(d.name.equalsIgnoreCase(n))return d;return null;}
    Device add(DevType t,float x,float y){
        String base; int cnt=1;
        switch(t){case ROUTER:base="Router";break;case SWITCH:base="Switch";break;case PC:base="PC";break;
            case ASA:base="ASA";break;case CLOUD:base="Cloud";break;case AP:base="AP";break;
            case LAPTOP:base="Laptop";break;case SERVER:base="Server";break;case HUB:base="Hub";break;default:base="Wireless";}
        while(devByName(base+cnt)!=null)cnt++;
        Device d=new Device(nextId++,base+cnt,t,x,y);devices.add(d);return d;
    }
    Link linkOf(int devId,String ifName){for(Link l:links){if(l.aDev==devId&&l.aIf.equalsIgnoreCase(ifName))return l;
        if(l.bDev==devId&&l.bIf.equalsIgnoreCase(ifName))return l;}return null;}
    boolean ifaceFree(int devId,String ifName){return linkOf(devId,ifName)==null;}
    // pick a free interface suitable for linking; prefer switch/hub fast ports, router gig, end Fa0, wireless LAN then WAN
    String freeIface(Device d,boolean preferWan){
        if(d.type==DevType.WIRELESS){String first=preferWan?"WAN":"LAN",second=preferWan?"LAN":"WAN";
            if(ifaceFree(d.id,first))return first; if(ifaceFree(d.id,second))return second; return null;}
        for(Iface f:d.ifaces){if(f.parent.length()>0)continue;if(f.name.startsWith("Vlan"))continue;
            if(f.name.startsWith("Dot11")||f.name.startsWith("Wireless"))continue;
            if(ifaceFree(d.id,f.name))return f.name;}
        return null;
    }
    void removeDevice(int id){devices.removeIf(d->d.id==id);links.removeIf(l->l.aDev==id||l.bDev==id);}
}

class Ip {
    static long parse(String s){if(s==null)return -1;String[] p=s.trim().split("\\.",-1);if(p.length!=4)return -1;
        long v=0;for(String x:p){
            if(x.length()==0||x.length()>3)return -1;
            if(x.length()>1&&x.charAt(0)=='0')return -1; // no leading zeros
            for(int i=0;i<x.length();i++)if(x.charAt(i)<'0'||x.charAt(i)>'9')return -1;
            int n=Integer.parseInt(x);if(n>255)return -1;v=(v<<8)|n;}return v;}
    static boolean valid(String s){return parse(s)>=0;}
    // contiguous mask only: ones then zeros (255.0.255.0 is illegal)
    static boolean validMask(String s){long m=parse(s);if(m<0)return false;
        long inv=(~m)&0xFFFFFFFFL;return (inv&(inv+1))==0;}
    // "" if usable host address, else reason (network/broadcast/etc)
    static String hostError(String ip,String mask){
        long i=parse(ip),m=parse(mask);
        if(i<0)return "IP 格式错误";
        if(!validMask(mask))return "掩码 "+mask+" 非连续（掩码必须是连续的 1 后跟连续的 0）";
        long first=(i>>24)&255;
        if(i==0||first>=224)return ip+" 不是可用的主机地址（0/组播/保留地址不能配给接口）";
        int pre=prefixLen(mask);
        if(pre<31){
            if((i&m)==i)return ip+"/"+pre+" 是网络地址，不能配给主机/接口";
            long bc=(i&m)|((~m)&0xFFFFFFFFL);
            if(i==bc)return ip+"/"+pre+" 是广播地址，不能配给主机/接口";}
        return "";}
    static String fmt(long v){return ((v>>24)&255)+"."+((v>>16)&255)+"."+((v>>8)&255)+"."+(v&255);}
    static long maskOf(String m){return parse(m);}
    static boolean inSubnet(String ip,String net,String mask){long i=parse(ip),n=parse(net),m=parse(mask);
        if(i<0||n<0||m<0)return false;return (i&m)==(n&m);}
    static String network(String ip,String mask){long i=parse(ip),m=parse(mask);if(i<0||m<0)return "";return fmt(i&m);}
    static int prefixLen(String mask){long m=parse(mask);if(m<0)return -1;return Long.bitCount(m);}
    static String maskFromPrefix(int p){if(p<0||p>32)return "";long m=p==0?0:(0xFFFFFFFFL<<(32-p))&0xFFFFFFFFL;return fmt(m);}
    static boolean wildcardMatch(String ip,String net,String wild){long i=parse(ip),n=parse(net),w=parse(wild);
        if(i<0||n<0||w<0)return false;long care=(~w)&0xFFFFFFFFL;return (i&care)==(n&care);}
    static boolean isPrivate(String ip){long v=parse(ip);if(v<0)return false;
        return inSubnet(ip,"10.0.0.0","255.0.0.0")||inSubnet(ip,"172.16.0.0","255.240.0.0")||inSubnet(ip,"192.168.0.0","255.255.0.0");}
    static String classfulMask(String ip){long v=parse(ip);if(v<0)return "255.255.255.0";long a=(v>>24)&255;
        if(a<128)return "255.0.0.0";if(a<192)return "255.255.0.0";return "255.255.255.0";}
}


// Pure touch geometry shared by CanvasView (client+dev) and tests:
// hit targets are judged in screen dp, never raw world units, so a
// zoomed-out canvas still offers a >=40dp finger target (D12/D13).
class TouchMath {
    static float minHitDp(){return 40f;}
    // world-unit half extent needed for a 40dp screen diameter
    static float halfWorldFor40dp(float scale,float density){
        float sc=Math.max(0.05f,scale),den=Math.max(0.5f,density);
        return 20f*den/sc;}
    static float deviceHalfW(float scale,float density){
        return Math.max(72f,halfWorldFor40dp(scale,density));}
    static float deviceHalfH(float scale,float density){
        return Math.max(70f,halfWorldFor40dp(scale,density));}
    static float linkRadiusWorld(float scale,float density){
        return Math.max(18f/Math.max(0.05f,scale)+8f,
            halfWorldFor40dp(scale,density));}
    static float padWorld(float scale,float density){
        return Math.max(6f,halfWorldFor40dp(scale,density));}
    static float hitDp(float worldSize,float scale,float density){
        return worldSize*Math.max(0.05f,scale)/Math.max(0.5f,density);}
    static float deviceHitDp(float scale,float density){
        return hitDp(deviceHalfW(scale,density)*2f,scale,density);}
    static float linkHitDp(float scale,float density){
        return hitDp(linkRadiusWorld(scale,density)*2f,scale,density);}
}
