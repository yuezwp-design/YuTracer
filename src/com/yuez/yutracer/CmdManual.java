package com.yuez.yutracer;
import java.util.*;
// Built-in command manual (Linux-manual style): IOS routing/switching,
// PC cmd, troubleshooting. Pure data, JVM-testable search.
class CmdManual {
    static class Entry {
        String cat,name,syntax,example,mode,desc;
        Entry(String c,String n,String s,String e,String m,String d){
            cat=c;name=n;syntax=s;example=e;mode=m;desc=d;}
    }
    static final String[] CATS={"全部","IOS基础","接口","VLAN交换","路由","服务与安全","ASA无线","PC命令","排障"};
    static ArrayList<Entry> all(){
        ArrayList<Entry> a=new ArrayList<Entry>();
        // IOS基础
        a.add(new Entry("IOS基础","enable","enable","enable","用户模式 >","进入特权模式，提示符变 #。"));
        a.add(new Entry("IOS基础","configure terminal","configure terminal","conf t","特权模式 #","进入全局配置模式，可缩写 conf t。"));
        a.add(new Entry("IOS基础","hostname","hostname <名称>","hostname R1","全局配置","改设备名，提示符随之变化。"));
        a.add(new Entry("IOS基础","show running-config","show running-config [interface <接口>]","show run","任意模式","看当前生效配置；加 interface 只看该口。"));
        a.add(new Entry("IOS基础","copy running-config startup-config","copy running-config startup-config","copy run start","特权模式 #","保存配置到启动配置。"));
        a.add(new Entry("IOS基础","show version","show version","show version","任意模式","型号与模拟引擎版本。"));
        a.add(new Entry("IOS基础","banner motd","banner motd #<文本>#","banner motd #Welcome#","全局配置","登录横幅，进 running-config。"));
        a.add(new Entry("IOS基础","enable secret","enable secret <密码>","enable secret cisco","全局配置","特权密码（显示为哈希）。"));
        a.add(new Entry("IOS基础","? 帮助与缩写","<命令前缀>? / ?","show ?","任意模式","? 列当前模式命令；命令可唯一前缀缩写，Tab 补全。"));
        // 接口
        a.add(new Entry("接口","interface","interface <接口>","interface FastEthernet0/0","全局配置","进入接口配置，如 fa0/0、gi0/1、se0/0/0。"));
        a.add(new Entry("接口","interface range","interface range <起>-<止>","interface range fa0/3 - 5","全局配置","批量配置一组接口。"));
        a.add(new Entry("接口","ip address","ip address <IP> <掩码>","ip address 192.168.1.1 255.255.255.0","接口配置","给三层口/SVI 配 IP；二层口会被拒绝。"));
        a.add(new Entry("接口","no shutdown","no shutdown / shutdown","no shutdown","接口配置","开启/关闭接口，路由器口默认关闭。"));
        a.add(new Entry("接口","description","description <说明>","description to-Switch1","接口配置","接口描述，进 running-config。"));
        a.add(new Entry("接口","show ip interface brief","show ip interface brief","show ip int brief","任意模式","接口 IP 与 up/down 一览，排障第一步。"));
        a.add(new Entry("接口","show interface","show interface <接口>","show interface Serial0/0/0","任意模式","接口详情；串口显示 HDLC/BW 1544/DCE-DTE。"));
        a.add(new Entry("接口","clock rate","clock rate <bit/s>","clock rate 64000","串口配置","串行链路 DCE 端提供时钟。"));
        a.add(new Entry("接口","encapsulation","encapsulation dot1Q <vlan>|ppp|hdlc","encapsulation dot1Q 10","子接口/串口","单臂路由子接口封装或串口封装。"));
        a.add(new Entry("接口","ip helper-address","ip helper-address <DHCP服务器IP>","ip helper-address 192.168.2.10","接口配置","DHCP 中继，跨网段分配地址。"));
        a.add(new Entry("接口","standby (HSRP)","standby <组> ip <虚拟IP>","standby 1 ip 192.168.1.254","接口配置","网关冗余虚拟 IP。"));
        // VLAN交换
        a.add(new Entry("VLAN交换","vlan","vlan <id> / name <名称>","vlan 10","全局配置","创建 VLAN 并命名。"));
        a.add(new Entry("VLAN交换","switchport mode access","switchport mode access","switchport mode access","接口配置","设为接入端口。"));
        a.add(new Entry("VLAN交换","switchport access vlan","switchport access vlan <id>","switchport access vlan 10","接口配置","把端口划入 VLAN（VLAN 须先创建）。"));
        a.add(new Entry("VLAN交换","switchport mode trunk","switchport mode trunk","switchport mode trunk","接口配置","设为干道口，承载多 VLAN。"));
        a.add(new Entry("VLAN交换","switchport trunk allowed vlan","switchport trunk allowed vlan <列表|all>","switchport trunk allowed vlan 10,20","接口配置","限制 trunk 允许的 VLAN。"));
        a.add(new Entry("VLAN交换","switchport trunk native vlan","switchport trunk native vlan <id>","switchport trunk native vlan 99","接口配置","trunk 本征 VLAN。"));
        a.add(new Entry("VLAN交换","show vlan brief","show vlan brief","show vlan brief","任意模式（交换机）","VLAN 与端口归属；路由器上报错。"));
        a.add(new Entry("VLAN交换","show interfaces trunk","show interfaces trunk","show interfaces trunk","任意模式","trunk 口状态与允许 VLAN。"));
        a.add(new Entry("VLAN交换","show mac address-table","show mac address-table","show mac address-table","任意模式（交换机）","MAC 学习表。"));
        a.add(new Entry("VLAN交换","spanning-tree mode","spanning-tree mode pvst|rapid-pvst|mst","spanning-tree mode rapid-pvst","全局配置（交换机）","生成树模式。"));
        a.add(new Entry("VLAN交换","spanning-tree portfast","spanning-tree portfast","spanning-tree portfast","接口配置","接入端口快速转发。"));
        a.add(new Entry("VLAN交换","show spanning-tree","show spanning-tree","show spanning-tree","任意模式（交换机）","根桥与端口角色/状态。"));
        a.add(new Entry("VLAN交换","switchport port-security","switchport port-security maximum <n> violation <方式>","switchport port-security maximum 2 violation restrict","接口配置","端口安全限 MAC 数。"));
        a.add(new Entry("VLAN交换","channel-group","channel-group <组> mode active|passive|on","channel-group 1 mode active","接口配置","链路聚合 EtherChannel。"));
        a.add(new Entry("VLAN交换","no switchport","no switchport","no switchport","接口配置","三层交换机端口改路由口。"));
        a.add(new Entry("VLAN交换","ip routing","ip routing / no ip routing","ip routing","全局配置（3560）","三层交换机启用跨 VLAN 路由；2960 拒绝。"));
        a.add(new Entry("VLAN交换","interface Vlan (SVI)","interface Vlan<id>","interface Vlan10","全局配置","SVI 网关接口，配 IP 后跨 VLAN 转发。"));
        // 路由
        a.add(new Entry("路由","ip route","ip route <网段> <掩码> <下一跳|出口>","ip route 192.168.2.0 255.255.255.0 10.0.0.2","全局配置","静态路由；以太网建议下一跳型。"));
        a.add(new Entry("路由","show ip route","show ip route [网段]","show ip route","任意模式","路由表 C/S/R/O/D 条目。"));
        a.add(new Entry("路由","router rip","router rip / network <网段> / version 2","router rip","全局配置","RIP 动态路由，network 宣告直连网。"));
        a.add(new Entry("路由","router ospf","router ospf <进程> / network <网> <反掩码> area <区>","network 10.0.0.0 0.0.0.255 area 0","全局配置","OSPF，区域须一致才建邻居。"));
        a.add(new Entry("路由","router eigrp","router eigrp <AS> / network <网> <反掩码>","router eigrp 100","全局配置","EIGRP，AS 号须一致。"));
        a.add(new Entry("路由","show ip ospf neighbor","show ip ospf neighbor","show ip ospf neighbor","任意模式","OSPF 邻居 FULL 状态。"));
        a.add(new Entry("路由","ping (IOS)","ping <目标IP>","ping 192.168.2.10","任意模式","!!!!! 通、..... 不通，含成功率。"));
        a.add(new Entry("路由","traceroute (IOS)","traceroute <目标IP>","traceroute 192.168.2.10","任意模式","逐跳路径，断点定位。"));
        a.add(new Entry("路由","show cdp neighbors","show cdp neighbors","show cdp neighbors","任意模式","直连邻居设备与端口；no cdp run 关闭。"));
        a.add(new Entry("路由","show arp","show arp","show arp","任意模式","ARP 表 IP-MAC-接口。"));
        // 服务与安全
        a.add(new Entry("服务与安全","access-list 标准","access-list <1-99> permit|deny <源> <反掩码>","access-list 1 permit 192.168.1.0 0.0.0.255","全局配置","标准 ACL 只看源地址。"));
        a.add(new Entry("服务与安全","access-list 扩展","access-list <100-199> permit|deny ip <源> <反> <目的> <反>","access-list 100 deny ip host 192.168.1.10 any","全局配置","扩展 ACL 看源+目的。"));
        a.add(new Entry("服务与安全","ip access-group","ip access-group <ACL> in|out","ip access-group 100 in","接口配置","把 ACL 挂到接口方向。"));
        a.add(new Entry("服务与安全","show access-lists","show access-lists","show access-lists","任意模式","ACL 条目一览。"));
        a.add(new Entry("服务与安全","ip nat inside/outside","ip nat inside / ip nat outside","ip nat inside","接口配置","标记 NAT 内/外接口。"));
        a.add(new Entry("服务与安全","ip nat inside source","ip nat inside source list <ACL> interface <接口> overload","ip nat inside source list 1 interface Gi0/1 overload","全局配置","PAT 地址转换上网。"));
        a.add(new Entry("服务与安全","ip dhcp pool","ip dhcp pool <名> / network / default-router / dns-server","ip dhcp pool LAN","全局配置","DHCP 地址池。"));
        a.add(new Entry("服务与安全","ip dhcp excluded-address","ip dhcp excluded-address <起> <止>","ip dhcp excluded-address 192.168.1.1 192.168.1.10","全局配置","排除不分配的地址。"));
        a.add(new Entry("服务与安全","show ip dhcp binding","show ip dhcp binding","show ip dhcp binding","任意模式","已分配地址绑定表。"));
        a.add(new Entry("服务与安全","show ip nat translations","show ip nat translations","show ip nat translations","任意模式","NAT 转换表。"));
        // ASA无线
        a.add(new Entry("ASA无线","nameif","nameif inside|outside","nameif inside","ASA 接口配置","ASA 接口命名，决定 NAT 角色。"));
        a.add(new Entry("ASA无线","security-level","security-level <0-100>","security-level 100","ASA 接口配置","安全级别，高→低默认通、低→高需 ACL。"));
        a.add(new Entry("ASA无线","show nameif","show nameif","show nameif","ASA 任意模式","接口名与安全级别。"));
        a.add(new Entry("ASA无线","ssid","ssid <名称>","ssid ClassWiFi","AP/无线全局配置","无线网络名，笔记本按此关联。"));
        a.add(new Entry("ASA无线","channel","channel <1-13>","channel 6","AP/无线全局配置","无线信道。"));
        a.add(new Entry("ASA无线","encryption","encryption 开放|WEP|WPA2 [密码]","encryption WPA2 12345678","AP/无线全局配置","无线加密与密码。"));
        // PC命令
        a.add(new Entry("PC命令","ipconfig","ipconfig [/all|/release|/renew]","ipconfig /all","PC 命令行","看 IP/掩码/网关/DNS；/renew 重新 DHCP。"));
        a.add(new Entry("PC命令","ping (PC)","ping <目标> [-n 次数] [-l 大小]","ping 192.168.1.1 -n 4","PC 命令行","连通性测试，含中文诊断行。"));
        a.add(new Entry("PC命令","tracert","tracert <目标>","tracert 192.168.2.10","PC 命令行","逐跳追踪路径。"));
        a.add(new Entry("PC命令","arp -a","arp -a / arp -d","arp -a","PC 命令行","看/清 ARP 缓存。"));
        a.add(new Entry("PC命令","nslookup","nslookup <域名>","nslookup www.school.local","PC 命令行","DNS 解析测试。"));
        a.add(new Entry("PC命令","netstat","netstat","netstat","PC 命令行","连接与监听端口。"));
        a.add(new Entry("PC命令","route print","route print","route print","PC 命令行","PC 路由表与默认网关。"));
        a.add(new Entry("PC命令","ftp / telnet / ssh","ftp|telnet|ssh <主机>","telnet 192.168.1.1","PC 命令行","应用层连通测试。"));
        a.add(new Entry("PC命令","ipconfig /flushdns","ipconfig /flushdns","ipconfig /flushdns","PC 命令行","清 DNS 缓存。"));
        // 排障
        a.add(new Entry("排障","排障顺序","ping 网关 → ping 对端 → tracert 断点","ping 192.168.1.254","通用","先同网段、再网关、再跨网段逐级定位。"));
        a.add(new Entry("排障","接口 down 检查","show ip interface brief","show ip int brief","路由器/交换机","administratively down = 没 no shutdown。"));
        a.add(new Entry("排障","无路由检查","show ip route","show ip route","路由器","缺静态/动态路由或下一跳非直连未装表。"));
        a.add(new Entry("排障","VLAN 不通检查","show vlan brief + show interfaces trunk","show vlan brief","交换机","access VLAN、trunk allowed、SVI 状态。"));
        a.add(new Entry("排障","DHCP 失败检查","ipconfig 看是否 169.254 APIPA","ipconfig /renew","PC","APIPA = 没拿到地址，查池/中继/连线。"));
        a.add(new Entry("排障","网关错配检查","route print / ipconfig","route print","PC","网关须与本机同网段且真实存在。"));
        a.add(new Entry("排障","ACL 拦截检查","show access-lists","show access-lists","路由器/ASA","隐含 deny all，顺序与方向。"));
        a.add(new Entry("排障","管道过滤","show ... | include|exclude|begin <文本>","show ip route | include 192.168","IOS 任意模式","长输出只看关心的行。"));
        return a;
    }
    static ArrayList<Entry> search(String cat,String q){
        ArrayList<Entry> out=new ArrayList<Entry>();
        String kw=q==null?"":q.trim().toLowerCase();
        for(Entry e:all()){
            if(cat!=null&&!cat.equals("全部")&&!e.cat.equals(cat))continue;
            if(kw.length()>0&&!(e.name+" "+e.syntax+" "+e.desc+" "+e.cat)
                    .toLowerCase().contains(kw))continue;
            out.add(e);}
        return out;
    }
}
