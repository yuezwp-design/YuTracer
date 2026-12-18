package com.yuez.yutracer;
import java.util.*;

class Quiz {
    String q,explain; String[] opts; int answer; // opts null = fill-in-blank
    String[] accept; // accepted fill answers (normalized compare)
    Quiz(String q,String[] opts,int answer,String explain){
        this.q=q;this.opts=opts;this.answer=answer;this.explain=explain;}
    static Quiz fill(String q,String[] accept,String explain){
        Quiz z=new Quiz(q,null,-1,explain);z.accept=accept;return z;}
    boolean isFill(){return opts==null;}
    boolean checkFill(String input){
        if(input==null)return false;
        String s=input.trim().toLowerCase().replace(" ","").replace("，",",");
        for(String a:accept)if(s.equals(a.toLowerCase().replace(" ","")))return true;
        return false;}
}

class Lab {
    String chapter,title,desc,steps,verify; // verify: "PC1>192.168.1.2" ping check or special
    Project project;
    // course-assignment extras (v1.5.0)
    String id="",knowledge="",commands=""; boolean course=false;
    ArrayList<Quiz> quiz=new ArrayList<Quiz>();
    ArrayList<String[]> goals=new ArrayList<String[]>(); // {label, spec}
    Lab(String ch,String t,String d,String s,String v,Project p){chapter=ch;title=t;desc=d;steps=s;verify=v;project=p;}
}

class Labs {
    static Device add(Project p,DevType t,String name,float x,float y){
        Device d=p.add(t,x,y);d.name=name;d.defaultName=name;return d;}
    static void link(Project p,Device a,String ai,Device b,String bi){
        p.links.add(new Link(p.nextId++,a.id,ai,b.id,bi,Engine.autoCable(a,b)));}
    static void ip(Device d,String ifName,String ip,String mask){
        Iface f=d.iface(ifName);f.ip=ip;f.mask=mask;f.up=true;}
    static void pcIp(Device pc,String ip,String gw,String dns){
        ip(pc,"FastEthernet0",ip,"255.255.255.0");pc.gateway=gw;pc.dns=dns;pc.pcMode="static";}
    static Project base(String name){Project p=new Project();p.name=name;return p;}

    static ArrayList<Lab> all(){
        ArrayList<Lab> labs=new ArrayList<Lab>();
        // ---------- 第1章 ----------
        {Project p=base("两台 PC 直连");
         Device a=add(p,DevType.PC,"PC1",180,300),b=add(p,DevType.PC,"PC2",620,300);
         pcIp(a,"192.168.1.1","","");pcIp(b,"192.168.1.2","","");
         link(p,a,"FastEthernet0",b,"FastEthernet0");
         labs.add(new Lab("第1章 计算机网络概述","两台 PC 直连 ping",
           "两台主机交叉线直连，同网段 IP 即可通信。",
           "1. 点 PC1 查看 IP 配置：192.168.1.1/24\n2. 点 PC2：192.168.1.2/24（同一网段）\n3. 打开 PC1 命令行，执行 ping 192.168.1.2\n4. 试试把 PC2 的 IP 改成 192.168.2.2 再 ping，观察断点提示",
           "PC1>192.168.1.2",p));}
        {Project p=base("交换机组建局域网");
         Device sw=add(p,DevType.SWITCH,"Switch1",400,240);
         Device a=add(p,DevType.PC,"PC1",150,480),b=add(p,DevType.PC,"PC2",400,520),c=add(p,DevType.PC,"PC3",650,480);
         pcIp(a,"192.168.1.1","","");pcIp(b,"192.168.1.2","","");pcIp(c,"192.168.1.3","","");
         link(p,a,"FastEthernet0",sw,"FastEthernet0/1");link(p,b,"FastEthernet0",sw,"FastEthernet0/2");
         link(p,c,"FastEthernet0",sw,"FastEthernet0/3");
         labs.add(new Lab("第1章 计算机网络概述","交换机组建局域网",
           "交换机连多台主机成局域网，星型拓扑。",
           "1. 三台 PC 分别是 192.168.1.1/.2/.3，掩码 /24\n2. PC1 命令行 ping 192.168.1.3\n3. 点交换机进 CLI，show mac address-table 看学到的 MAC",
           "PC1>192.168.1.3",p));}
        // ---------- 第2章 ----------
        {Project p=base("线缆类型选择");
         Device a=add(p,DevType.PC,"PC1",150,300),sw=add(p,DevType.SWITCH,"Switch1",420,300),b=add(p,DevType.PC,"PC2",690,300);
         pcIp(a,"192.168.1.1","","");pcIp(b,"192.168.1.2","","");
         link(p,a,"FastEthernet0",sw,"FastEthernet0/1");link(p,b,"FastEthernet0",sw,"FastEthernet0/2");
         labs.add(new Lab("第2章 物理层","直通线 / 交叉线 / 光纤",
           "同类交叉、异类直通、光纤通用；选错链路不通。",
           "1. 当前 PC-交换机是直通线，PC1 ping 192.168.1.2 正常\n2. 点连线删除后用交叉线重连，观察红点与 ping 断点原因\n3. 用光纤重连，恢复连通\n4. 连线时选「自动」由系统选对线缆",
           "PC1>192.168.1.2",p));}
        {Project p=base("端口开关与集线器对比");
         Device hub=add(p,DevType.HUB,"Hub1",400,240);
         Device a=add(p,DevType.PC,"PC1",150,480),b=add(p,DevType.PC,"PC2",400,520),c=add(p,DevType.PC,"PC3",650,480);
         pcIp(a,"192.168.1.1","","");pcIp(b,"192.168.1.2","","");pcIp(c,"192.168.1.3","","");
         link(p,a,"FastEthernet0",hub,"FastEthernet0/1");link(p,b,"FastEthernet0",hub,"FastEthernet0/2");
         link(p,c,"FastEthernet0",hub,"FastEthernet0/3");
         labs.add(new Lab("第2章 物理层","集线器 vs 交换机",
           "集线器广播转发，交换机按 MAC 转发。",
           "1. PC1 ping 192.168.1.2 正常（集线器广播转发）\n2. 对比上一章交换机实验：交换机有 MAC 地址表，集线器没有\n3. 路由器接口默认关闭，进 CLI 执行 no shutdown 才亮绿点",
           "PC1>192.168.1.2",p));}
        // ---------- 第3章 ----------
        {Project p=base("VLAN 划分与隔离");
         Device sw=add(p,DevType.SWITCH,"Switch1",400,240);
         sw.vlans.put(10,"Sales");sw.vlans.put(20,"Tech");
         Device a=add(p,DevType.PC,"PC1",150,480),b=add(p,DevType.PC,"PC2",400,520),c=add(p,DevType.PC,"PC3",650,480);
         pcIp(a,"192.168.1.1","","");pcIp(b,"192.168.1.2","","");pcIp(c,"192.168.1.3","","");
         link(p,a,"FastEthernet0",sw,"FastEthernet0/1");link(p,b,"FastEthernet0",sw,"FastEthernet0/2");
         link(p,c,"FastEthernet0",sw,"FastEthernet0/3");
         sw.iface("FastEthernet0/1").swMode="access";sw.iface("FastEthernet0/1").accessVlan=10;
         sw.iface("FastEthernet0/2").swMode="access";sw.iface("FastEthernet0/2").accessVlan=10;
         sw.iface("FastEthernet0/3").swMode="access";sw.iface("FastEthernet0/3").accessVlan=20;
         labs.add(new Lab("第3章 数据链路层","VLAN 划分与隔离",
           "PC1/PC2 在 VLAN 10，PC3 在 VLAN 20，跨 VLAN 不通。",
           "1. PC1 ping 192.168.1.2（同 VLAN 10）成功\n2. PC1 ping 192.168.1.3（VLAN 20）失败，看断点原因\n3. 交换机 CLI：show vlan brief、show mac address-table\n4. 配置命令：vlan 10 / interface fa0/1 / switchport mode access / switchport access vlan 10",
           "PC1>192.168.1.2",p));}
        {Project p=base("Trunk 跨交换机 VLAN");
         Device s1=add(p,DevType.SWITCH,"Switch1",260,240),s2=add(p,DevType.SWITCH,"Switch2",560,240);
         s1.vlans.put(10,"Sales");s2.vlans.put(10,"Sales");
         Device a=add(p,DevType.PC,"PC1",150,500),b=add(p,DevType.PC,"PC2",670,500);
         pcIp(a,"192.168.1.1","","");pcIp(b,"192.168.1.2","","");
         link(p,a,"FastEthernet0",s1,"FastEthernet0/1");link(p,b,"FastEthernet0",s2,"FastEthernet0/1");
         link(p,s1,"GigabitEthernet0/1",s2,"GigabitEthernet0/1");
         s1.iface("FastEthernet0/1").swMode="access";s1.iface("FastEthernet0/1").accessVlan=10;
         s2.iface("FastEthernet0/1").swMode="access";s2.iface("FastEthernet0/1").accessVlan=10;
         s1.iface("GigabitEthernet0/1").swMode="trunk";s2.iface("GigabitEthernet0/1").swMode="trunk";
         labs.add(new Lab("第3章 数据链路层","Trunk 跨交换机",
           "Trunk 承载多个 VLAN，跨交换机同 VLAN 互通。",
           "1. PC1 ping 192.168.1.2 成功（跨交换机同 VLAN）\n2. 交换机 CLI：show vlan brief 看端口归属\n3. 配置命令：interface gi0/1 / switchport mode trunk\n4. 试试 switchport trunk allowed vlan 20 后再 ping，观察 VLAN 被拦截",
           "PC1>192.168.1.2",p));}
        // ---------- 第4章 ----------
        {Project p=base("IP 子网划分");
         Device sw=add(p,DevType.SWITCH,"Switch1",400,240);
         Device a=add(p,DevType.PC,"PC1",150,480),b=add(p,DevType.PC,"PC2",400,520),c=add(p,DevType.PC,"PC3",650,480);
         ip(a,"FastEthernet0","192.168.1.10","255.255.255.128");
         ip(b,"FastEthernet0","192.168.1.20","255.255.255.128");
         ip(c,"FastEthernet0","192.168.1.130","255.255.255.128");
         link(p,a,"FastEthernet0",sw,"FastEthernet0/1");link(p,b,"FastEthernet0",sw,"FastEthernet0/2");
         link(p,c,"FastEthernet0",sw,"FastEthernet0/3");
         labs.add(new Lab("第4章 网络层","IP 地址与子网划分",
           "/24 借 1 位划两个 /25：PC1/PC2 同子网，PC3 异子网。",
           "1. PC1 ping 192.168.1.20 成功（同 /25 子网）\n2. PC1 ping 192.168.1.130 失败：不同网段且无网关\n3. 算一算：/25 的网络地址、广播地址、可用主机数（126）",
           "PC1>192.168.1.20",p));}
        {Project p=base("单臂路由 VLAN 间通信");
         Device sw=add(p,DevType.SWITCH,"Switch1",400,330),r=add(p,DevType.ROUTER,"Router1",400,130);
         sw.vlans.put(10,"Sales");sw.vlans.put(20,"Tech");
         Device a=add(p,DevType.PC,"PC1",170,560),b=add(p,DevType.PC,"PC2",630,560);
         pcIp(a,"192.168.10.2","192.168.10.1","");pcIp(b,"192.168.20.2","192.168.20.1","");
         link(p,a,"FastEthernet0",sw,"FastEthernet0/1");link(p,b,"FastEthernet0",sw,"FastEthernet0/2");
         link(p,sw,"GigabitEthernet0/1",r,"GigabitEthernet0/0");
         sw.iface("FastEthernet0/1").swMode="access";sw.iface("FastEthernet0/1").accessVlan=10;
         sw.iface("FastEthernet0/2").swMode="access";sw.iface("FastEthernet0/2").accessVlan=20;
         sw.iface("GigabitEthernet0/1").swMode="trunk";
         Iface g0=r.iface("GigabitEthernet0/0");g0.up=true;
         Iface s10=new Iface("GigabitEthernet0/0.10");s10.parent="GigabitEthernet0/0";s10.dot1q=10;
         s10.ip="192.168.10.1";s10.mask="255.255.255.0";s10.up=true;r.ifaces.add(s10);
         Iface s20=new Iface("GigabitEthernet0/0.20");s20.parent="GigabitEthernet0/0";s20.dot1q=20;
         s20.ip="192.168.20.1";s20.mask="255.255.255.0";s20.up=true;r.ifaces.add(s20);
         labs.add(new Lab("第4章 网络层","单臂路由 VLAN 间通信",
           "子接口做 VLAN 10/20 网关，Trunk 上行转发。",
           "1. PC1 ping 192.168.20.2 成功（跨 VLAN 经路由器）\n2. 路由器 CLI：show ip route 看两条直连路由\n3. 关键命令：interface g0/0.10 / encapsulation dot1Q 10 / ip address 192.168.10.1 255.255.255.0\n4. 物理口 g0/0 记得 no shutdown",
           "PC1>192.168.20.2",p));}
        {Project p=base("静态路由");
         Device r1=add(p,DevType.ROUTER,"Router1",280,260),r2=add(p,DevType.ROUTER,"Router2",540,260);
         Device a=add(p,DevType.PC,"PC1",130,520),b=add(p,DevType.PC,"PC2",690,520);
         pcIp(a,"192.168.1.2","192.168.1.1","");pcIp(b,"192.168.2.2","192.168.2.1","");
         ip(r1,"GigabitEthernet0/0","192.168.1.1","255.255.255.0");
         ip(r1,"GigabitEthernet0/1","10.0.0.1","255.255.255.252");
         ip(r2,"GigabitEthernet0/0","192.168.2.1","255.255.255.0");
         ip(r2,"GigabitEthernet0/1","10.0.0.2","255.255.255.252");
         r1.staticRoutes.add(new RouteCfg("192.168.2.0","255.255.255.0","10.0.0.2",""));
         r2.staticRoutes.add(new RouteCfg("192.168.1.0","255.255.255.0","10.0.0.1",""));
         link(p,a,"FastEthernet0",r1,"GigabitEthernet0/0");link(p,b,"FastEthernet0",r2,"GigabitEthernet0/0");
         link(p,r1,"GigabitEthernet0/1",r2,"GigabitEthernet0/1");
         labs.add(new Lab("第4章 网络层","静态路由",
           "手工静态路由互通两个局域网。",
           "1. PC1 ping 192.168.2.2 成功\n2. Router1 CLI：show ip route，S 开头的是静态路由\n3. 配置命令：ip route 192.168.2.0 255.255.255.0 10.0.0.2\n4. 删掉一条（no ip route ...）再 ping，看无路由断点",
           "PC1>192.168.2.2",p));}
        {Project p=base("RIP 动态路由");
         Device r1=add(p,DevType.ROUTER,"Router1",200,260),r2=add(p,DevType.ROUTER,"Router2",420,200),r3=add(p,DevType.ROUTER,"Router3",640,260);
         Device a=add(p,DevType.PC,"PC1",110,520),b=add(p,DevType.PC,"PC2",730,520);
         pcIp(a,"192.168.1.2","192.168.1.1","");pcIp(b,"192.168.3.2","192.168.3.1","");
         ip(r1,"GigabitEthernet0/0","192.168.1.1","255.255.255.0");ip(r1,"GigabitEthernet0/1","10.0.0.1","255.255.255.252");
         ip(r2,"GigabitEthernet0/0","10.0.0.2","255.255.255.252");ip(r2,"GigabitEthernet0/1","10.0.0.5","255.255.255.252");
         ip(r3,"GigabitEthernet0/0","192.168.3.1","255.255.255.0");ip(r3,"GigabitEthernet0/1","10.0.0.6","255.255.255.252");
         for(Device r:new Device[]{r1,r2,r3}){r.ripOn=true;r.ripVersion=2;}
         r1.ripNets.add("192.168.1.0");r1.ripNets.add("10.0.0.0");
         r2.ripNets.add("10.0.0.0");
         r3.ripNets.add("192.168.3.0");r3.ripNets.add("10.0.0.0");
         link(p,a,"FastEthernet0",r1,"GigabitEthernet0/0");link(p,b,"FastEthernet0",r3,"GigabitEthernet0/0");
         link(p,r1,"GigabitEthernet0/1",r2,"GigabitEthernet0/0");link(p,r2,"GigabitEthernet0/1",r3,"GigabitEthernet0/1");
         labs.add(new Lab("第4章 网络层","RIP 动态路由",
           "RIP 按跳数选路，三台路由器自动学路由。",
           "1. PC1 ping 192.168.3.2 成功\n2. Router1 CLI：show ip route，R 开头是 RIP 学到的路由\n3. 配置命令：router rip / version 2 / network 192.168.1.0 / network 10.0.0.0\n4. show ip protocols 查看 RIP 宣告网段",
           "PC1>192.168.3.2",p));}
        {Project p=base("OSPF 动态路由");
         Device r1=add(p,DevType.ROUTER,"Router1",200,260),r2=add(p,DevType.ROUTER,"Router2",420,200),r3=add(p,DevType.ROUTER,"Router3",640,260);
         Device a=add(p,DevType.PC,"PC1",110,520),b=add(p,DevType.PC,"PC2",730,520);
         pcIp(a,"192.168.1.2","192.168.1.1","");pcIp(b,"192.168.3.2","192.168.3.1","");
         ip(r1,"GigabitEthernet0/0","192.168.1.1","255.255.255.0");ip(r1,"GigabitEthernet0/1","10.0.0.1","255.255.255.252");
         ip(r2,"GigabitEthernet0/0","10.0.0.2","255.255.255.252");ip(r2,"GigabitEthernet0/1","10.0.0.5","255.255.255.252");
         ip(r3,"GigabitEthernet0/0","192.168.3.1","255.255.255.0");ip(r3,"GigabitEthernet0/1","10.0.0.6","255.255.255.252");
         for(Device r:new Device[]{r1,r2,r3}){r.ospfOn=true;r.ospfPid=1;}
         r1.ospfNets.add(new OspfNet("192.168.1.0","0.0.0.255",0));r1.ospfNets.add(new OspfNet("10.0.0.0","0.0.0.255",0));
         r2.ospfNets.add(new OspfNet("10.0.0.0","0.0.0.255",0));
         r3.ospfNets.add(new OspfNet("192.168.3.0","0.0.0.255",0));r3.ospfNets.add(new OspfNet("10.0.0.0","0.0.0.255",0));
         link(p,a,"FastEthernet0",r1,"GigabitEthernet0/0");link(p,b,"FastEthernet0",r3,"GigabitEthernet0/0");
         link(p,r1,"GigabitEthernet0/1",r2,"GigabitEthernet0/0");link(p,r2,"GigabitEthernet0/1",r3,"GigabitEthernet0/1");
         labs.add(new Lab("第4章 网络层","OSPF 动态路由",
           "OSPF 按代价选路，反掩码宣告网段。",
           "1. PC1 ping 192.168.3.2 成功\n2. Router1 CLI：show ip route，O 开头是 OSPF 路由\n3. 配置命令：router ospf 1 / network 192.168.1.0 0.0.0.255 area 0",
           "PC1>192.168.3.2",p));}
        {Project p=base("ACL 访问控制");
         Device r1=add(p,DevType.ROUTER,"Router1",400,260);
         Device a=add(p,DevType.PC,"PC1",150,520),b=add(p,DevType.PC,"PC2",400,560),srv=add(p,DevType.SERVER,"Server1",670,520);
         pcIp(a,"192.168.1.2","192.168.1.1","");pcIp(b,"192.168.1.3","192.168.1.1","");
         ip(srv,"FastEthernet0","192.168.2.2","255.255.255.0");srv.gateway="192.168.2.1";
         ip(r1,"GigabitEthernet0/0","192.168.1.1","255.255.255.0");
         ip(r1,"GigabitEthernet0/1","192.168.2.1","255.255.255.0");
         ArrayList<AclRule> rules=new ArrayList<AclRule>();
         AclRule deny=new AclRule(10,false);deny.srcNet="192.168.1.2";deny.srcWild="0.0.0.0";deny.anyDst=true;rules.add(deny);
         AclRule permit=new AclRule(20,true);permit.anySrc=true;permit.anyDst=true;rules.add(permit);
         r1.acls.put("100",rules);r1.iface("GigabitEthernet0/0").aclIn="100";
         Device sw=add(p,DevType.SWITCH,"Switch1",260,400);
         link(p,a,"FastEthernet0",sw,"FastEthernet0/1");link(p,b,"FastEthernet0",sw,"FastEthernet0/2");
         link(p,sw,"GigabitEthernet0/1",r1,"GigabitEthernet0/0");
         link(p,srv,"FastEthernet0",r1,"GigabitEthernet0/1");
         labs.add(new Lab("第4章 网络层","ACL 访问控制列表",
           "ACL 100 拒 PC1、放行其他，末尾隐含拒绝。",
           "1. PC2 ping 192.168.2.2 成功\n2. PC1 ping 192.168.2.2 被 ACL 拦截，看断点提示\n3. Router1 CLI：show access-lists\n4. 配置命令：access-list 100 deny ip host 192.168.1.2 any / access-list 100 permit ip any any / interface g0/0 / ip access-group 100 in",
           "PC2>192.168.2.2",p));}
        {Project p=base("NAT 地址转换");
         Device r1=add(p,DevType.ROUTER,"Router1",400,260);
         Device a=add(p,DevType.PC,"PC1",150,520),srv=add(p,DevType.SERVER,"Server1",670,520);
         pcIp(a,"192.168.1.2","192.168.1.1","");
         ip(srv,"FastEthernet0","200.0.0.2","255.255.255.0");srv.gateway="200.0.0.1";
         ip(r1,"GigabitEthernet0/0","192.168.1.1","255.255.255.0");
         ip(r1,"GigabitEthernet0/1","200.0.0.1","255.255.255.0");
         r1.iface("GigabitEthernet0/0").natRole="inside";r1.iface("GigabitEthernet0/1").natRole="outside";
         ArrayList<AclRule> rules=new ArrayList<AclRule>();
         AclRule permit=new AclRule(10,true);permit.srcNet="192.168.1.0";permit.srcWild="0.0.0.255";permit.anyDst=true;rules.add(permit);
         r1.acls.put("1",rules);
         NatCfg nat=new NatCfg();nat.acl="1";nat.iface="GigabitEthernet0/1";nat.overload=true;r1.natCfgs.add(nat);
         link(p,a,"FastEthernet0",r1,"GigabitEthernet0/0");link(p,srv,"FastEthernet0",r1,"GigabitEthernet0/1");
         labs.add(new Lab("第4章 网络层","NAT 地址转换",
           "内网地址转出口公网地址 200.0.0.1（PAT）。",
           "1. PC1 ping 200.0.0.2 成功，结果里显示 NAT 转换\n2. Router1 CLI：show ip nat 查看配置；ping 200.0.0.2\n3. 关键命令：接口标 inside/outside，再配 access-list 1 permit 192.168.1.0 0.0.0.255 与 ip nat inside source list 1 interface g0/1 overload",
           "PC1>200.0.0.2",p));}
        // ---------- 第5章 ----------
        {Project p=base("运输层 TCP 与 UDP");
         Device sw=add(p,DevType.SWITCH,"Switch1",400,260);
         Device a=add(p,DevType.PC,"PC1",170,520),srv=add(p,DevType.SERVER,"Server1",630,520);
         pcIp(a,"192.168.1.2","","192.168.1.10");
         ip(srv,"FastEthernet0","192.168.1.10","255.255.255.0");
         srv.dnsRecords.put("www.yutracer.local","192.168.1.10");
         srv.httpText="YuTracer 运输层实验：你正在用 TCP 80 端口访问我。";
         link(p,a,"FastEthernet0",sw,"FastEthernet0/1");link(p,srv,"FastEthernet0",sw,"FastEthernet0/2");
         labs.add(new Lab("第5章 运输层","TCP / UDP 与端口",
           "DNS 用 UDP 53，Web 用 TCP 80，真实走完整过程。",
           "1. PC1 浏览器访问 www.yutracer.local，看 UDP 解析与 TCP 握手\n2. 思考：为什么 DNS 用 UDP 而 Web 用 TCP？\n3. 常见端口：FTP 21、Telnet 23、SMTP 25、DNS 53、HTTP 80、HTTPS 443",
           "WEB:PC1>www.yutracer.local",p));}
        // ---------- 第6章 ----------
        {Project p=base("DHCP 自动获取地址");
         Device r1=add(p,DevType.ROUTER,"Router1",400,200),sw=add(p,DevType.SWITCH,"Switch1",400,380);
         Device a=add(p,DevType.PC,"PC1",170,600),b=add(p,DevType.LAPTOP,"Laptop1",630,600);
         ip(r1,"GigabitEthernet0/0","192.168.1.1","255.255.255.0");
         DhcpPool pool=new DhcpPool("LAN");pool.net="192.168.1.0";pool.mask="255.255.255.0";
         pool.gateway="192.168.1.1";pool.dns="192.168.1.1";r1.dhcpPools.put("LAN",pool);
         r1.dhcpExcluded.add(new String[]{"192.168.1.1","192.168.1.10"});
         a.pcMode="dhcp";b.pcMode="dhcp";
         link(p,r1,"GigabitEthernet0/0",sw,"GigabitEthernet0/1");
         link(p,a,"FastEthernet0",sw,"FastEthernet0/1");link(p,b,"FastEthernet0",sw,"FastEthernet0/2");
         labs.add(new Lab("第6章 应用层","DHCP 自动获取 IP",
           "PC 自动获取 IP/网关/DNS，保留地址先排除。",
           "1. 点 PC1 -> IP 配置 -> 选 DHCP -> 获取 IP\n2. Laptop1 同样获取，地址不冲突\n3. Router1 CLI：show ip dhcp binding 看租约\n4. 配置命令：ip dhcp excluded-address 192.168.1.1 192.168.1.10 / ip dhcp pool LAN / network 192.168.1.0 255.255.255.0 / default-router 192.168.1.1",
           "DHCP:PC1",p));}
        {Project p=base("DNS 与 Web 综合");
         Device sw=add(p,DevType.SWITCH,"Switch1",400,260);
         Device a=add(p,DevType.PC,"PC1",170,520),srv=add(p,DevType.SERVER,"Server1",630,520);
         pcIp(a,"192.168.1.2","","192.168.1.10");
         ip(srv,"FastEthernet0","192.168.1.10","255.255.255.0");
         srv.dnsRecords.put("www.example.local","192.168.1.10");
         srv.httpText="欢迎访问 www.example.local\n这是 YuTracer 服务器上的 Web 页面。";
         link(p,a,"FastEthernet0",sw,"FastEthernet0/1");link(p,srv,"FastEthernet0",sw,"FastEthernet0/2");
         labs.add(new Lab("第6章 应用层","DNS 域名解析 + Web 访问",
           "先 DNS 解析域名，再 HTTP 访问服务器。",
           "1. PC1 浏览器访问 www.example.local\n2. 看解析过程：查 DNS 得 IP，再发 HTTP GET\n3. 点 Server1 改 DNS 记录和网页内容，再访问试试\n4. PC1 命令行 ping www.example.local 也可以",
           "WEB:PC1>www.example.local",p));}
        {Project p=base("综合实验 DHCP+DNS+Web+路由");
         Device r1=add(p,DevType.ROUTER,"Router1",400,180),sw=add(p,DevType.SWITCH,"Switch1",240,380);
         Device a=add(p,DevType.PC,"PC1",130,620),srv=add(p,DevType.SERVER,"Server1",670,520);
         ip(r1,"GigabitEthernet0/0","192.168.1.1","255.255.255.0");
         ip(r1,"GigabitEthernet0/1","192.168.2.1","255.255.255.0");
         DhcpPool pool=new DhcpPool("LAN");pool.net="192.168.1.0";pool.mask="255.255.255.0";
         pool.gateway="192.168.1.1";pool.dns="192.168.2.10";r1.dhcpPools.put("LAN",pool);
         r1.dhcpExcluded.add(new String[]{"192.168.1.1","192.168.1.10"});
         a.pcMode="dhcp";
         ip(srv,"FastEthernet0","192.168.2.10","255.255.255.0");srv.gateway="192.168.2.1";
         srv.dnsRecords.put("www.school.local","192.168.2.10");
         srv.httpText="校园网综合实验完成：DHCP + DNS + Web + 路由全部打通。";
         link(p,r1,"GigabitEthernet0/0",sw,"GigabitEthernet0/1");
         link(p,a,"FastEthernet0",sw,"FastEthernet0/1");
         link(p,srv,"FastEthernet0",r1,"GigabitEthernet0/1");
         labs.add(new Lab("第6章 应用层","综合实验：DHCP+DNS+Web+路由",
           "DHCP 获取地址，跨网段 DNS+Web 访问。",
           "1. PC1 IP 配置选 DHCP 获取 IP（网关 .1，DNS 192.168.2.10）\n2. PC1 浏览器访问 www.school.local\n3. PC1 命令行 tracert 192.168.2.10 看路径经 Router1",
           "DHCPWEB:PC1>www.school.local",p));}
        return labs;
    }

    // ---------- 课程作业实验 (v1.5.0): Yue's 6 real course assignments ----------
    static java.util.HashSet<String> quizPassedIds=new java.util.HashSet<String>();
    static Lab courseLab(String id,String ch,String t,String d,String s,Project p){
        Lab l=new Lab(ch,t,d,s,"",p);l.id=id;l.course=true;return l;}
    static void goal(Lab l,String label,String spec){l.goals.add(new String[]{label,spec});}

    static ArrayList<Lab> courseLabs(){
        ArrayList<Lab> labs=new ArrayList<Lab>();
        // ===== 作业1 实验一（第1章）=====
        {Project p=base("实验一 · 交换机组网");
         Device sw=add(p,DevType.SWITCH,"Switch0",400,230);
         Device a=add(p,DevType.PC,"PC0",180,500),b=add(p,DevType.PC,"PC1",620,500);
         link(p,a,"FastEthernet0",sw,"FastEthernet0/1");
         link(p,b,"FastEthernet0",sw,"FastEthernet0/2");
         Lab l=courseLab("hw1","第1章 计算机网络概述","实验一 · 认识网络与交换机组网",
           "2 台 PC + 交换机组网，配 IP 后互 ping。",
           "1. 先做下方知识自测 3 题\n2. 打开拓扑，PC0/PC1 已连 Switch0，未配 IP\n3. PC0 配 IP：192.168.1.1/24\n4. PC1 配 IP：192.168.1.2/24（同网段）\n5. PC0 命令行验证：ping 192.168.1.2\n6. 回实验指导点「检查结果」",p);
         l.knowledge="【定义】地理位置不同、功能独立的计算机用通信线路连接，在协议管理下实现资源共享与信息传递。\n【功能】数据通信（最基本）、资源共享、分布式处理、提高可靠性、负载均衡。\n【分类】按范围：LAN/MAN/WAN；按拓扑：总线/星型/环型/网状；按介质：有线/无线。\n本实验是星型局域网，交换机为中心节点。";
         l.commands="ping 192.168.1.2\nipconfig\nshow mac address-table";
         l.quiz.add(new Quiz("计算机网络最基本的功能是？",
           new String[]{"资源共享","数据通信","分布式处理","提高可靠性"},1,
           "数据通信是网络最基本的功能，资源共享等都建立在数据通信之上。"));
         l.quiz.add(new Quiz("网络协议的三要素是？",
           new String[]{"语法、语义、同步","地址、端口、路由","物理、数据链路、网络","发送、接收、确认"},0,
           "协议三要素：语法（数据格式）、语义（控制信息含义）、同步（时序关系）。"));
         l.quiz.add(new Quiz("以交换机为中心、主机都连到中心节点的拓扑结构是？",
           new String[]{"总线型","环型","星型","网状型"},2,
           "星型拓扑以中心节点（交换机/集线器）为核心，本实验就是星型。"));
         goal(l,"PC0 能 ping 通 PC1（192.168.1.2）","ping:PC0>192.168.1.2");
         labs.add(l);}
        // ===== 作业2 VLAN（第3章）=====
        {Project p=base("实验2 · VLAN 配置");
         Device s0=add(p,DevType.SWITCH,"Switch0",240,210),s1=add(p,DevType.SWITCH,"Switch1",560,210);
         String[] ips={"192.168.0.1","192.168.0.2","192.168.0.3","192.168.0.4",
                       "192.168.0.5","192.168.0.6","192.168.0.7","192.168.0.8"};
         Device[] pcs=new Device[8];
         for(int i=0;i<8;i++){
             float x=90+(i%4)*205, y=i<4?470:660;
             pcs[i]=add(p,DevType.PC,"PC"+i,x,y);pcIp(pcs[i],ips[i],"","");}
         // S0 Fa0/1-4 = PC0,PC1,PC4,PC5 ; S1 Fa0/1-4 = PC2,PC3,PC6,PC7
         link(p,pcs[0],"FastEthernet0",s0,"FastEthernet0/1");
         link(p,pcs[1],"FastEthernet0",s0,"FastEthernet0/2");
         link(p,pcs[4],"FastEthernet0",s0,"FastEthernet0/3");
         link(p,pcs[5],"FastEthernet0",s0,"FastEthernet0/4");
         link(p,pcs[2],"FastEthernet0",s1,"FastEthernet0/1");
         link(p,pcs[3],"FastEthernet0",s1,"FastEthernet0/2");
         link(p,pcs[6],"FastEthernet0",s1,"FastEthernet0/3");
         link(p,pcs[7],"FastEthernet0",s1,"FastEthernet0/4");
         link(p,s0,"FastEthernet0/5",s1,"FastEthernet0/5");
         Lab l=courseLab("hw2","第3章 数据链路层","实验2 · 数据链路层 VLAN 配置",
           "两台 2960 + 8 台 PC：先验互通，再划 VLAN10/20。",
           "【实验A 验互通】1. 打开拓扑，PC0 跨交换机验证：ping 192.168.0.3，应通（都在默认 VLAN1）\n【实验B 划 VLAN】1. 两台交换机都进 CLI：enable；configure terminal\n2. 建 VLAN：vlan 10；exit；vlan 20；exit\n3. Fa0/1、Fa0/2 划 VLAN10：interface fa0/1；switchport mode access；switchport access vlan 10；exit；interface fa0/2；switchport mode access；switchport access vlan 10；exit\n4. Fa0/3、Fa0/4 划 VLAN20：interface fa0/3；switchport mode access；switchport access vlan 20；exit；interface fa0/4；switchport mode access；switchport access vlan 20；exit\n5. 互连口做 trunk：interface fa0/5；switchport mode trunk\n6. 验证同 VLAN 通：ping 192.168.0.3（PC0 发）；ping 192.168.0.7（PC4 发）\n7. 验证跨 VLAN 不通：ping 192.168.0.5（PC0 发）\n8. 点「检查结果」",p);
         l.knowledge="VLAN 把交换机端口逻辑划分成多个广播域：同 VLAN 直通，不同 VLAN 二层隔离（互通需三层，见单臂路由）。\nAccess 口只属一个 VLAN、接终端；Trunk 口承载多个 VLAN（802.1Q 标签），交换机互连用 trunk。\n本拓扑 Fa0/1、Fa0/2 属 VLAN10，Fa0/3、Fa0/4 属 VLAN20，Fa0/5 trunk。IP 同网段，隔离靠 VLAN。";
         l.commands="enable / configure terminal\nvlan 10\ninterface fa0/1\nswitchport mode access\nswitchport access vlan 10\ninterface fa0/5\nswitchport mode trunk\nshow vlan brief";
         l.quiz.add(new Quiz("下列工作在数据链路层的设备是？",
           new String[]{"集线器","交换机","路由器","中继器"},1,
           "交换机按 MAC 地址转发，工作在数据链路层；集线器/中继器是物理层，路由器是网络层。"));
         l.quiz.add(new Quiz("划分 VLAN 的主要作用是？",
           new String[]{"提高带宽","隔离广播域、增强安全与管理灵活性","代替路由器","增加端口数量"},1,
           "VLAN 隔离广播域，不同 VLAN 不能直接二层通信，便于管理与安全。"));
         goal(l,"同 VLAN10 跨交换机通：PC0 ping 192.168.0.3","ping:PC0>192.168.0.3");
         goal(l,"同 VLAN20 跨交换机通：PC4 ping 192.168.0.7","ping:PC4>192.168.0.7");
         goal(l,"不同 VLAN 隔离：PC0 ping 192.168.0.5 不通","noping:PC0>192.168.0.5");
         labs.add(l);}
        // ===== 作业3 网络层计算（第4章）=====
        {Project p=base("作业3 · 网络层计算");
         Device sw=add(p,DevType.SWITCH,"Switch0",400,230);
         Device a=add(p,DevType.PC,"PC0",180,500),b=add(p,DevType.PC,"PC1",620,500);
         pcIp(a,"192.168.1.10","","");pcIp(b,"192.168.1.20","","");
         link(p,a,"FastEthernet0",sw,"FastEthernet0/1");
         link(p,b,"FastEthernet0",sw,"FastEthernet0/2");
         Lab l=courseLab("hw3","第4章 网络层","作业3 · 网络层地址计算与 IP 头部",
           "网络地址、IP 分类、子网划分、IPv4 头部解析。",
           "1. 展开知识点讲解，逐题做知识自测\n2. 用子网计算器验算网络地址与划分\n3. 拓扑验证同网段：ping 192.168.1.20（PC0 发）\n4. 自测全对后点「检查结果」",p);
         l.knowledge="【网络地址】IP 与掩码逐位与（AND）：192.168.1.10 与 255.255.255.0 → 192.168.1.0；172.16.5.20 与 255.255.0.0 → 172.16.0.0。主机位全 0 是网络地址、全 1 是广播地址，都不能分给主机。\n【地址分类】A 类首字节 1~126（默认掩码 /8）；B 类 128~191（/16）；C 类 192~223（/24）；D 类 224~239 用于组播；E 类 240~255 保留实验。127 是环回地址。\n【子网划分】202.168.1.0 掩码 255.255.255.224 即 /27：向主机位借 3 位 → 子网数 2^3=8 个；主机位剩 5 位 → 每子网可用主机 2^5-2=30 台。\n【IPv4 头部】Version=4；Header Length=20 字节（无选项）；Total Length=60 字节（头部 20 + 数据 40）；Identification=0x3bd7（分片标识）；TTL=64（每过一台路由器减 1）；Protocol=ICMP（协议号 1，如 ping）；Source=192.168.2.10；Destination=14.215.177.38。";
         l.commands="顶部菜单 → 子网计算器：输入 IP 与掩码验算。";
         l.quiz.add(Quiz.fill("192.168.1.10 / 255.255.255.0 的网络地址是？",
           new String[]{"192.168.1.0"},"IP 与掩码相与：主机位清零 → 192.168.1.0。"));
         l.quiz.add(Quiz.fill("172.16.5.20 / 255.255.0.0 的网络地址是？",
           new String[]{"172.16.0.0"},"掩码 /16，前两段是网络位 → 172.16.0.0。"));
         l.quiz.add(new Quiz("B 类 IP 地址首字节范围是？",
           new String[]{"1~126","128~191","192~223","224~239"},1,
           "A 类 1~126，B 类 128~191，C 类 192~223，D 类 224~239（组播），E 类 240~255（保留）。"));
         l.quiz.add(new Quiz("D 类地址（224~239）的用途是？",
           new String[]{"组播","环回测试","私有地址","广播"},0,
           "D 类用于组播（multicast）；E 类 240~255 保留。"));
         l.quiz.add(Quiz.fill("202.168.1.0 掩码 255.255.255.224 可划分子网个数？（只填数字）",
           new String[]{"8","8个"},"/27 向主机位借 3 位，子网数 2^3=8。"));
         l.quiz.add(Quiz.fill("上题每子网可用主机数？（只填数字）",
           new String[]{"30","30台"},"主机位剩 5 位，2^5-2=30（减网络与广播地址）。"));
         l.quiz.add(Quiz.fill("某 IPv4 报文头部：Version 4、Header 20、Total 60、ID 0x3bd7、TTL 64、Protocol ICMP、源 192.168.2.10、目的 14.215.177.38。其中数据部分长度是？（只填数字，单位字节）",
           new String[]{"40","40字节"},"数据长度 = 总长度 60 - 头部 20 = 40 字节。"));
         l.quiz.add(new Quiz("上题中 TTL=64 的作用是？",
           new String[]{"限制报文生存跳数，防环路无限转发","表示端口号","表示优先级","表示分片数"},0,
           "TTL 每过一台路由器减 1，减到 0 丢弃，防止报文在环路中无限转发。"));
         goal(l,"知识自测全部答对","quiz:hw3");
         labs.add(l);}
        // ===== 作业4 静态路由（第4章）=====
        {Project p=base("静态路由配置");
         Device pc0=add(p,DevType.PC,"PC0",90,430),pc1=add(p,DevType.PC,"PC1",720,430);
         Device r1=add(p,DevType.ROUTER,"R1",230,220),r2=add(p,DevType.ROUTER,"R2",405,220),r3=add(p,DevType.ROUTER,"R3",580,220);
         pcIp(pc0,"192.168.1.1","192.168.1.254","");pcIp(pc1,"192.168.4.1","192.168.4.254","");
         ip(r1,"FastEthernet0/0","192.168.1.254","255.255.255.0");
         ip(r1,"FastEthernet0/1","192.168.2.1","255.255.255.0");
         ip(r2,"FastEthernet0/0","192.168.2.2","255.255.255.0");
         ip(r2,"FastEthernet0/1","192.168.3.1","255.255.255.0");
         ip(r3,"FastEthernet0/0","192.168.3.2","255.255.255.0");
         ip(r3,"FastEthernet0/1","192.168.4.254","255.255.255.0");
         link(p,pc0,"FastEthernet0",r1,"FastEthernet0/0");
         link(p,r1,"FastEthernet0/1",r2,"FastEthernet0/0");
         link(p,r2,"FastEthernet0/1",r3,"FastEthernet0/0");
         link(p,r3,"FastEthernet0/1",pc1,"FastEthernet0");
         Lab l=courseLab("hw4","第4章 网络层","静态路由配置",
           "PC0 经 R1—R2—R3 到 PC1，静态路由自己配。",
           "1. 接口 IP 已预置（见知识点），只配静态路由\n2. R1 去 .3/.4 网段，下一跳 R2：ip route 192.168.3.0 255.255.255.0 192.168.2.2；ip route 192.168.4.0 255.255.255.0 192.168.2.2\n3. R2 去 .1 下一跳 R1、去 .4 下一跳 R3：ip route 192.168.1.0 255.255.255.0 192.168.2.1；ip route 192.168.4.0 255.255.255.0 192.168.3.2\n4. R3 去 .1/.2 网段，下一跳 R2：ip route 192.168.1.0 255.255.255.0 192.168.3.1；ip route 192.168.2.0 255.255.255.0 192.168.3.1\n5. 每台验证路由表：show ip route（S=静态）\n6. PC0 验证：ping 192.168.4.1，通后点「检查结果」",p);
         l.knowledge="【接口规划】R1 Fa0/0=192.168.1.254、Fa0/1=192.168.2.1；R2 Fa0/0=192.168.2.2、Fa0/1=192.168.3.1；R3 Fa0/0=192.168.3.2、Fa0/1=192.168.4.254。\n静态路由手工配置，适合小型固定拓扑，变化不自动调整。往返都要有路，下一跳须是直连网段内相邻接口 IP。\n默认路由匹配所有未知网段，边缘路由器常用。";
         l.commands="enable\nconfigure terminal\nip route 192.168.1.0 255.255.255.0 192.168.2.1\nshow ip route";
         goal(l,"PC0 能 ping 通 PC1（192.168.4.1）","ping:PC0>192.168.4.1");
         goal(l,"R1 路由表含到 192.168.4.0 的静态路由","route:R1:S:192.168.4.0");
         goal(l,"R3 路由表含到 192.168.1.0 的静态路由","route:R3:S:192.168.1.0");
         labs.add(l);}
        // ===== 作业5 动态路由 RIP+OSPF（第4章）=====
        {Project p=base("动态路由配置");
         Device pc0=add(p,DevType.PC,"PC0",90,430),pc1=add(p,DevType.PC,"PC1",720,430);
         Device r0=add(p,DevType.ROUTER,"R0",230,220),r1=add(p,DevType.ROUTER,"R1",405,220),r2=add(p,DevType.ROUTER,"R2",580,220);
         pcIp(pc0,"192.168.1.1","192.168.1.254","");pcIp(pc1,"192.168.4.1","192.168.4.254","");
         ip(r0,"FastEthernet0/0","192.168.1.254","255.255.255.0");
         ip(r0,"FastEthernet0/1","192.168.2.254","255.255.255.0");
         ip(r1,"FastEthernet0/0","192.168.2.253","255.255.255.0");
         ip(r1,"FastEthernet0/1","192.168.3.253","255.255.255.0");
         ip(r2,"FastEthernet0/0","192.168.3.254","255.255.255.0");
         ip(r2,"FastEthernet0/1","192.168.4.254","255.255.255.0");
         link(p,pc0,"FastEthernet0",r0,"FastEthernet0/0");
         link(p,r0,"FastEthernet0/1",r1,"FastEthernet0/0");
         link(p,r1,"FastEthernet0/1",r2,"FastEthernet0/0");
         link(p,r2,"FastEthernet0/1",pc1,"FastEthernet0");
         Lab l=courseLab("hw5","第4章 网络层","动态路由配置（RIP + OSPF）",
           "同一拓扑先配 RIP，再配 OSPF（Area 1/0/2）。",
           "【实验A RIP】1. 三台都进 RIP：enable；configure terminal；router rip；version 2\n2. R0 宣告直连网段：network 192.168.1.0；network 192.168.2.0\n3. R1 宣告：network 192.168.2.0；network 192.168.3.0\n4. R2 宣告：network 192.168.3.0；network 192.168.4.0\n5. R0 验证出现 R 路由：show ip route；PC0 验证：ping 192.168.4.1\n【实验B OSPF】1. 区域：.1 网段 Area 1，.2/.3 骨干 Area 0，.4 网段 Area 2\n2. R0：router ospf 1；network 192.168.1.0 0.0.0.255 area 1；network 192.168.2.0 0.0.0.255 area 0\n3. R1：router ospf 1；network 192.168.2.0 0.0.0.255 area 0；network 192.168.3.0 0.0.0.255 area 0\n4. R2：router ospf 1；network 192.168.3.0 0.0.0.255 area 0；network 192.168.4.0 0.0.0.255 area 2\n5. 验证出现 O 路由：show ip route，ping 仍通后点「检查结果」",p);
         l.knowledge="【RIP】距离矢量，按跳数选路（最大 15 跳），简单、收敛慢，适合小型网络。\n【OSPF】链路状态，Dijkstra 按代价选路，收敛快；区域分层，骨干 Area 0 必须存在，其他区域连到骨干。\n动态路由自动学远端网段、拓扑变化自动收敛，与静态路由根本不同。";
         l.commands="router rip\nversion 2\nnetwork 192.168.1.0\nrouter ospf 1\nnetwork 192.168.1.0 0.0.0.255 area 1\nshow ip route\nshow ip protocols";
         goal(l,"PC0 能 ping 通 PC1（192.168.4.1）","ping:PC0>192.168.4.1");
         goal(l,"R0 路由表含 RIP 学到的 192.168.4.0（R）","route:R0:R:192.168.4.0");
         goal(l,"R0 路由表含 OSPF 学到的 192.168.4.0（O）","route:R0:O:192.168.4.0");
         labs.add(l);}
        // ===== 作业6 单臂路由（第4章）=====
        {Project p=base("单臂路由");
         Device r=add(p,DevType.ROUTER,"Router0",400,140);
         Device sw=add(p,DevType.SWITCH,"Switch0",400,340);
         Device pc0=add(p,DevType.PC,"PC0",170,600),pc1=add(p,DevType.PC,"PC1",630,600);
         pcIp(pc0,"192.168.1.1","192.168.1.254","");pcIp(pc1,"192.168.2.1","192.168.2.254","");
         link(p,pc0,"FastEthernet0",sw,"FastEthernet0/1");
         link(p,pc1,"FastEthernet0",sw,"FastEthernet0/2");
         link(p,sw,"FastEthernet0/3",r,"FastEthernet0/0");
         Lab l=courseLab("hw6","第4章 网络层","单臂路由（VLAN 间路由）",
           "PC0 属 VLAN10、PC1 属 VLAN20，单臂路由互通。",
           "1. Switch0 建 VLAN：vlan 10；exit；vlan 20；exit\n2. Fa0/1 划 VLAN10：interface fa0/1；switchport mode access；switchport access vlan 10；exit\n3. Fa0/2 划 VLAN20：interface fa0/2；switchport mode access；switchport access vlan 20；exit\n4. 上行口 trunk：interface fa0/3；switchport mode trunk\n5. Router0 物理口开启（不配 IP）：interface fa0/0；no shutdown；exit\n6. 子接口 .10 做 VLAN10 网关：interface fa0/0.10；encapsulation dot1Q 10；ip address 192.168.1.254 255.255.255.0；exit\n7. 子接口 .20 做 VLAN20 网关：interface fa0/0.20；encapsulation dot1Q 20；ip address 192.168.2.254 255.255.255.0\n8. PC0 验证：ping 192.168.2.1，通后点「检查结果」",p);
         l.knowledge="单臂路由：一个物理口划分子接口，各做一个 VLAN 的网关，上行 trunk 用 802.1Q 标签区分。\n跨 VLAN 经三层转发：PC0 发网关 .1.254，路由器从子接口 .20 转给 PC1。\n易错：物理口未开启、dot1Q 号与 access vlan 不一致、PC 网关指错。";
         l.commands="vlan 10\nswitchport mode access\nswitchport access vlan 10\nswitchport mode trunk\ninterface fa0/0\nno shutdown\ninterface fa0/0.10\nencapsulation dot1Q 10\nip address 192.168.1.254 255.255.255.0\nshow ip route\nshow vlan brief";
         goal(l,"跨 VLAN 通：PC0 ping 192.168.2.1","ping:PC0>192.168.2.1");
         goal(l,"反向通：PC1 ping 192.168.1.1","ping:PC1>192.168.1.1");
         labs.add(l);}
        return labs;
    }
    static ArrayList<Lab> allLabs(){
        ArrayList<Lab> out=new ArrayList<Lab>();out.addAll(courseLabs());out.addAll(all());return out;}

    // Activity Instructions objectives (PT style), derived from the lab goal
    static ArrayList<String> objectives(Lab lab){
        ArrayList<String> o=new ArrayList<String>();
        if(!lab.goals.isEmpty()){
            for(String[] g:lab.goals)o.add(g[0]);
            return o;}
        o.add("按实验拓扑完成设备连接与基本配置");
        String v=lab.verify;
        if(v.startsWith("DHCPWEB:"))o.add("PC 通过 DHCP 获取 IP，并用域名访问 Web 服务器");
        else if(v.startsWith("DHCP:"))o.add(v.substring(5)+" 通过 DHCP 自动获取 IP/网关/DNS");
        else if(v.startsWith("WEB:"))o.add("PC 通过 DNS 解析域名并打开 Web 页面");
        else {String[] parts=v.split(">");
            o.add(parts[0]+" 能 ping 通 "+(parts.length>1?parts[1]:"目标"));}
        o.add("验证连通性并能说明报文路径/断点原因");
        return o;
    }
    // Check Results: really verify each objective against the CURRENT project
    // via the engine. Returns rows {objective, "1"/"0", detail}.
    // one course goal spec -> {label,"1"/"0",detail}; real engine checks,
    // including negative goals (VLAN isolation must NOT ping)
    static boolean dhcpDone(Device pc){
        if(pc==null||!"dhcp".equals(pc.pcMode))return false;
        Iface f=pc.iface("FastEthernet0");
        return f!=null&&f.hasIp()&&!f.ip.startsWith("169.254.")
            &&pc.gateway.length()>0;}
    static int endAccessVlan(Project p,Device pc){
        if(pc==null)return -1;
        java.util.ArrayDeque<Device> qq=new java.util.ArrayDeque<Device>();
        java.util.HashSet<Integer> seen=new java.util.HashSet<Integer>();
        qq.add(pc);seen.add(pc.id);
        while(!qq.isEmpty()){
            Device cur=qq.poll();
            for(Link l:p.links){
                int oid=l.aDev==cur.id?l.bDev:(l.bDev==cur.id?l.aDev:-1);
                if(oid<0||seen.contains(oid))continue;
                String oif=l.aDev==cur.id?l.bIf:l.aIf;
                Device other=p.dev(oid);if(other==null)continue;
                Iface of=other.iface(oif);if(of==null)continue;
                if(other.type==DevType.SWITCH&&!of.routed
                        &&!"trunk".equals(of.swMode))return of.accessVlan;
                if(other.type==DevType.HUB){seen.add(oid);qq.add(other);}}}
        return -1;}
    static String[] checkGoal(String[] g,Project p,Engine e){
        String label=g[0],spec=g[1];boolean ok=false;String detail="";
        try{
            if(spec.startsWith("ping:")||spec.startsWith("noping:")){
                boolean want=spec.startsWith("ping:");
                String[] parts=spec.substring(spec.indexOf(':')+1).split(">");
                Device pc=p.devByName(parts[0]);
                if(pc==null)detail="找不到设备 "+parts[0]+"（是否打开了本实验拓扑？）";
                else{SimResult r=e.ping(pc,parts[1]);
                    if(want){ok=r.ok;
                        detail=r.ok?"ping 通，路径："+joinHops(r.hops)
                            :"不通："+r.reason;}
                    else{
                        // Isolation only counts with positive evidence:
                        // both ends really in different access VLANs.
                        // A dead link / shutdown / wrong IP is not VLAN
                        // isolation and must not turn green.
                        Device dst=e.deviceByIp(parts[1]);
                        int sv=endAccessVlan(p,pc);
                        int tv=dst==null?-1:endAccessVlan(p,dst);
                        ok=!r.ok&&sv>0&&tv>0&&sv!=tv;
                        detail=r.ok?"ping 通了（本目标要求隔离不通，说明 VLAN 还没划对）"
                            :ok?"不通且已确认隔离："+pc.name+" 在 VLAN "+sv
                                +"，目标在 VLAN "+tv
                            :"不通，但未确认是 VLAN 隔离（"+pc.name+" VLAN "
                                +(sv>0?""+sv:"未知")+"，目标 VLAN "
                                +(tv>0?""+tv:"未知")+"；断线/shutdown/错 IP 不算隔离达成）："
                                +r.reason;}}}
            else if(spec.startsWith("route:")){
                String[] parts=spec.split(":");
                Device d=p.devByName(parts[1]);
                if(d==null)detail="找不到设备 "+parts[1];
                else{for(RouteEntry r:e.routes(d))
                        if(r.net.equals(parts[3])&&r.code.equals(parts[2])
                            &&Ip.prefixLen(r.mask)<=24
                            &&(r.nextHop.length()>0||r.iface.length()>0))ok=true;
                    detail=ok?d.name+" 路由表含 "+parts[2]+" "+parts[3]
                        :d.name+" 路由表还没有 "+parts[2]+" 路由到 "+parts[3]
                         +"（show ip route 查看，检查配置是否完整）";}}
            else if(spec.startsWith("quiz:")){
                ok=quizPassedIds.contains(spec.substring(5));
                detail=ok?"知识自测已全部答对":"知识自测还没全部答对，在实验指导页逐题完成";}
            else detail="未知检查项 "+spec;
        }catch(Exception ex){ok=false;detail="检查异常："+ex.getMessage();}
        return new String[]{label,ok?"1":"0",detail};
    }
    // v2.2: is the current project this lab's topology? Name must match
    // and every preset device must still exist; otherwise Check Results
    // would run against the wrong topology ("找不到设备 R0").
    static boolean isLabProject(Lab lab,Project p){
        if(p==null||!p.name.equals(lab.project.name))return false;
        for(Device d:lab.project.devices)
            if(p.devByName(d.name)==null)return false;
        return true;
    }
    // v2.2: live objective checklist states for the guide page.
    // Side-effect free (never requests DHCP / mutates the project):
    // 1 = done (green check), 0 = not yet.
    static int[] objectiveStates(Lab lab,Project p){
        ArrayList<String> objs=objectives(lab);
        int[] st=new int[objs.size()];
        if(!isLabProject(lab,p))return st;
        Engine e=new Engine(p);
        if(!lab.goals.isEmpty()){
            for(int i=0;i<lab.goals.size()&&i<st.length;i++)
                st[i]=checkGoal(lab.goals.get(i),p,e)[1].equals("1")?1:0;
            return st;}
        int upLinks=0;for(Link l:p.links)if(e.linkUp(l))upLinks++;
        st[0]=(p.devices.size()>=2&&upLinks>0)?1:0;
        boolean ok=false;String v=lab.verify;
        try{
            if(v.startsWith("DHCPWEB:")){String[] parts=v.substring(8).split(">");
                Device pc=p.devByName(parts[0]);
                ok=pc!=null&&pc.iface("FastEthernet0")!=null
                    &&pc.iface("FastEthernet0").hasIp()&&e.fetchWeb(pc,parts[1]).ok;}
            else if(v.startsWith("DHCP:")){Device pc=p.devByName(v.substring(5));
                ok=dhcpDone(pc);}
            else if(v.startsWith("WEB:")){String[] parts=v.substring(4).split(">");
                Device pc=p.devByName(parts[0]);
                ok=pc!=null&&e.fetchWeb(pc,parts[1]).ok;}
            else{String[] parts=v.split(">");
                Device pc=p.devByName(parts[0]);
                ok=pc!=null&&parts.length>1&&e.ping(pc,parts[1]).ok;}
        }catch(Exception ex){ok=false;}
        if(st.length>1)st[1]=ok?1:0;
        if(st.length>2)st[2]=ok?1:0;
        return st;
    }
    static ArrayList<String[]> checkResults(Lab lab,Project orig){
        // Checking must never mutate the student's topology
        // (DHCP goals used to allocate / APIPA-rewrite real IPs).
        Project p=Json.projectFromJson(Json.projectToJson(orig));
        ArrayList<String[]> rows=new ArrayList<String[]>();
        if(!lab.goals.isEmpty()){
            Engine e=new Engine(p);
            for(String[] g:lab.goals)rows.add(checkGoal(g,p,e));
            return rows;}
        ArrayList<String> objs=objectives(lab);
        Engine e=new Engine(p);
        int upLinks=0;for(Link l:p.links)if(e.linkUp(l))upLinks++;
        boolean topoOk=p.devices.size()>=2&&upLinks>0;
        rows.add(new String[]{objs.get(0),topoOk?"1":"0",
            "设备 "+p.devices.size()+" 台，连通链路 "+upLinks+"/"+p.links.size()+" 条"});
        String v=lab.verify;boolean ok=false;String detail="";
        try{
            if(v.startsWith("DHCPWEB:")){String[] parts=v.substring(8).split(">");
                Device pc=p.devByName(parts[0]);
                if(pc==null)detail="找不到设备 "+parts[0];
                else{Engine.WebResult wr=e.fetchWeb(pc,parts[1]);
                    ok=dhcpDone(pc)&&wr.ok;
                    detail=(dhcpDone(pc)?"已通过 DHCP 获取地址"
                        :"尚未通过 DHCP 获取地址（在 PC 的 IP 配置/命令行执行 DHCP 获取，检查不代做）")
                        +"；"+(wr.ok?"已打开 "+parts[1]:wr.reason);}}
            else if(v.startsWith("DHCP:")){Device pc=p.devByName(v.substring(5));
                if(pc==null)detail="找不到设备 "+v.substring(5);
                else{ok=dhcpDone(pc);
                    detail=ok?"已通过 DHCP 获取 "+pc.iface("FastEthernet0").ip
                        +"，网关 "+pc.gateway
                        :"尚未通过 DHCP 获取地址（静态 IP 不算；在 PC 上执行 DHCP 获取后再检查，检查不代做）";}}
            else if(v.startsWith("WEB:")){String[] parts=v.substring(4).split(">");
                Device pc=p.devByName(parts[0]);
                if(pc==null)detail="找不到设备 "+parts[0];
                else{Engine.WebResult wr=e.fetchWeb(pc,parts[1]);
                    ok=wr.ok;detail=wr.ok?"已打开 "+parts[1]+"（"+wr.resolvedIp+"）":wr.reason;}}
            else{String[] parts=v.split(">");
                Device pc=p.devByName(parts[0]);
                if(pc==null)detail="找不到设备 "+parts[0];
                else{SimResult r=e.ping(pc,parts[1]);ok=r.ok;
                    detail=r.ok?"ping 通，路径："+joinHops(r.hops):"不通："+r.reason;}}
        }catch(Exception ex){ok=false;detail="检查异常："+ex.getMessage();}
        rows.add(new String[]{objs.get(1),ok?"1":"0",detail});
        rows.add(new String[]{objs.get(2),ok?"1":"0",
            ok?"连通性验证通过，可在模拟模式逐跳查看路径":"先修复上面的断点再重新检查"});
        return rows;
    }
    static String joinHops(ArrayList<String> hops){
        StringBuilder b=new StringBuilder();
        for(String h:hops){if(b.length()>0)b.append(" -> ");b.append(h);}
        return b.toString();
    }
}
