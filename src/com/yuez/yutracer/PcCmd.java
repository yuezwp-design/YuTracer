package com.yuez.yutracer;
import java.util.*;

// PC command prompt output in real Windows cmd / Packet Tracer PC style.
// Pure logic (no Android) so JVM tests and previews use the exact strings
// the device shows. Breakpoint diagnosis stays as one Chinese line after
// the authentic output, so students still learn where the packet died.
class PcCmd {
    static String banner(){return "Packet Tracer PC Command Line 1.0\n\n";}
    static String prompt(){return "C:\\>";}
    static boolean exited=false;
    // interactive ftp/telnet/ssh sessions keyed by PC device id
    static final HashMap<Integer,Cli> CLI_SESSIONS=new HashMap<Integer,Cli>();
    static final HashMap<Integer,String> FTP_SESSIONS=new HashMap<Integer,String>();
    static final HashMap<Integer,String> SSH_PENDING=new HashMap<Integer,String>();
    static void resetSessions(){CLI_SESSIONS.clear();FTP_SESSIONS.clear();
        SSH_PENDING.clear();exited=false;}
    static void recordConn(Device pc,String proto,String local,String foreign,String state){
        String row=proto+"|"+local+"|"+foreign+"|"+state;
        pc.netConns.remove(row);pc.netConns.add(row);
        while(pc.netConns.size()>20)pc.netConns.remove(0);}

    static String exec(Project p,Device pc,String raw){
        String line=raw==null?"":raw.trim();
        if(line.length()==0)return "";
        // QC11: Windows accepts ipconfig/all (no space)
        if(line.toLowerCase().startsWith("ipconfig/"))
            line="ipconfig "+line.substring("ipconfig".length());
        String[] toks=line.split("\\s+");
        String c=toks[0].toLowerCase();
        Engine eng=new Engine(p);
        // inside telnet/ssh session: lines go to the remote IOS CLI
        Cli sess=CLI_SESSIONS.get(pc.id);
        if(sess!=null){
            if(c.equals("exit")&&sess.mode.equals("user")){
                CLI_SESSIONS.remove(pc.id);
                return "Connection closed by foreign host.";}
            String out=sess.exec(line);
            return (out.length()>0?out+"\n":"")+sess.prompt();}
        if(SSH_PENDING.containsKey(pc.id)){
            String host=SSH_PENDING.remove(pc.id);
            Device target=eng.deviceByIp(eng.resolveHost(pc,host));
            if(target==null)return "Connection closed.";
            String want=target.enableSecret.length()>0?target.enableSecret
                :target.enablePassword.length()>0?target.enablePassword
                :target.linePassword;
            if(want.length()>0&&!line.equals(want))
                return "Permission denied, please try again.\nConnection closed.";
            Cli cli=new Cli(p,target); // user mode; enable still gated
            CLI_SESSIONS.put(pc.id,cli);
            recordConn(pc,"TCP",localIp(pc)+":49152",eng.resolveHost(pc,host)+":22","ESTABLISHED");
            return "Welcome to "+target.name+" (SSH)\n"+cli.prompt();}
        String ftpHost=FTP_SESSIONS.get(pc.id);
        if(ftpHost!=null)return ftpSession(p,eng,pc,ftpHost,toks);
        if(c.equals("help")||c.equals("?"))return help();
        if(c.equals("cls"))return "__CLS__";
        if(c.equals("exit")){exited=true;return "";}
        if(c.equals("hostname"))return pc.name;
        if(c.equals("ipconfig"))return ipconfigCmd(p,eng,pc,toks);
        if(c.equals("arp"))return arpCmd(eng,pc,toks);
        if(c.equals("nslookup"))return nslookup(p,eng,pc,toks);
        if(c.equals("netstat"))return netstatCmd(pc,toks);
        if(c.equals("route"))return routeCmd(pc,toks);
        if(c.equals("ping"))return ping(p,eng,pc,toks,false);
        if(c.equals("tracert")||c.equals("traceroute"))return ping(p,eng,pc,toks,true);
        if(c.equals("ftp"))return ftpCmd(p,eng,pc,toks);
        if(c.equals("tftp"))return tftpCmd(p,eng,pc,toks);
        if(c.equals("telnet"))return telnetCmd(p,eng,pc,toks,false);
        if(c.equals("ssh"))return telnetCmd(p,eng,pc,toks,true);
        return "'"+toks[0]+"' is not recognized as an internal or external command,\n"
            +"operable program or batch file.";
    }

    static String help(){
        return "For more information on a specific command, type HELP command-name\n"
            +"ARP           Displays and modifies the IP-to-Physical address\n"
            +"              translation tables used by address resolution protocol\n"
            +"CLS           Clears the screen\n"
            +"EXIT          Quits the command prompt\n"
            +"HOSTNAME      Prints the name of the current host\n"
            +"IPCONFIG      Displays all current TCP/IP network configuration values\n"
            +"              (IPCONFIG /ALL for full configuration)\n"
            +"NETSTAT       Displays protocol statistics and current TCP/IP\n"
            +"              network connections\n"
            +"NSLOOKUP      Displays information that you can use to diagnose\n"
            +"              Domain Name System (DNS) infrastructure\n"
            +"PING          Verifies IP-level connectivity to another TCP/IP computer\n"
            +"ROUTE         Manipulates network routing tables (ROUTE PRINT/ADD/DELETE)\n"
            +"FTP           Transfers files to/from an FTP server (FTP <host>)\n"
            +"TFTP          Transfers files via TFTP (TFTP -i <host> GET|PUT <file>)\n"
            +"TELNET        Remote login to a router/switch (TELNET <host>)\n"
            +"SSH           Secure remote login (SSH <host>)\n"
            +"TRACERT       Determines the path taken to a destination";
    }

    static String macDash(Device d){return d.mac().replace(':','-').toLowerCase();}

    static String ipconfig(Device pc,boolean all){
        Iface f=pc.iface("FastEthernet0");
        String ip=f!=null&&f.hasIp()?f.ip:"0.0.0.0";
        String mask=f!=null&&f.hasIp()?f.mask:"0.0.0.0";
        StringBuilder b=new StringBuilder("Windows IP Configuration\n\n\n");
        if(all){
            b.append("   Host Name . . . . . . . . . . . . : ").append(pc.name).append("\n");
            b.append("   Primary Dns Suffix  . . . . . . . :\n");
            b.append("   Node Type . . . . . . . . . . . . : Hybrid\n");
            b.append("   IP Routing Enabled. . . . . . . . : No\n\n");
        }
        if(!all)b.append("   Host Name . . . . . . . . . . . . : ").append(pc.name).append("\n\n");
        b.append("Ethernet adapter FastEthernet0:\n\n");
        b.append("   Connection-specific DNS Suffix  . :\n");
        if(!all)b.append("   Physical Address. . . . . . . . . : ").append(macDash(pc)).append("\n");
        if(all){
            b.append("   Description . . . . . . . . . . . : FastEthernet0\n");
            b.append("   Physical Address. . . . . . . . . : ").append(macDash(pc)).append("\n");
            b.append("   DHCP Enabled. . . . . . . . . . . : ")
             .append("dhcp".equals(pc.pcMode)?"Yes":"No").append("\n");
            b.append("   Autoconfiguration Enabled . . . . : Yes\n");
        }
        b.append(ip.startsWith("169.254.")
            ?"   Autoconfiguration IPv4 Address. . : "
            :"   IPv4 Address. . . . . . . . . . . : ").append(ip)
         .append(ip.startsWith("169.254.")?" (APIPA，DHCP 失败自动专用地址)":"").append("\n");
        b.append("   Subnet Mask . . . . . . . . . . . : ").append(mask).append("\n");
        b.append("   Default Gateway . . . . . . . . . : ").append(pc.gateway).append("\n");
        b.append("   DNS Servers . . . . . . . . . . . : ").append(pc.dns).append("\n");
        return b.toString().trim();
    }

    static String localIp(Device pc){
        Iface f=pc.iface("FastEthernet0");
        return f!=null&&f.hasIp()?f.ip:"0.0.0.0";}
    static String ipconfigCmd(Project p,Engine eng,Device pc,String[] toks){
        String sub=toks.length>1?toks[1].toLowerCase():"";
        Iface f=pc.iface("FastEthernet0");
        if(sub.equals("/flushdns"))
            return "Windows IP Configuration\n\nSuccessfully flushed the DNS Resolver Cache.";
        if(sub.equals("/displaydns"))
            return "Windows IP Configuration\n\n    No records in DNS cache"
                +"（本模拟器不缓存 DNS，每次实时查询）";
        if(sub.equals("/release")){
            if(f!=null){f.ip="";f.mask="";}
            pc.gateway="";pc.dns="";
            return "Windows IP Configuration\n\nEthernet adapter FastEthernet0:\n\n"
                +"   Connection-specific DNS Suffix  . :\n"
                +"   IPv4 Address. . . . . . . . . . . : 0.0.0.0\n"
                +"   Subnet Mask . . . . . . . . . . . : 0.0.0.0\n"
                +"   Default Gateway . . . . . . . . . :";}
        if(sub.equals("/renew")){
            // D-2: engine failure path sets APIPA + mode=dhcp and
            // clears gateway/DNS; old static IP is never kept.
            String msg=eng.dhcpRequest(pc);
            boolean ok=msg.contains("获取成功");
            return ipconfig(pc,false)
                +"\n诊断："+(ok?msg:"DHCP 获取失败："+msg);}
        return ipconfig(pc,sub.equals("/all"));}
    static String arpCmd(Engine eng,Device pc,String[] toks){
        String sub=toks.length>1?toks[1].toLowerCase():"-a";
        if(sub.equals("-d")||sub.equals("/d")){
            String target=toks.length>2?toks[2]:"*";
            if(target.equals("*")){
                for(String[] r:eng.arpTable(pc))pc.arpDeleted.add(r[0]);
                pc.arpStatic.clear();
                return "";}
            pc.arpDeleted.add(target);pc.arpStatic.remove(target);
            return "";}
        if(sub.equals("-s")&&toks.length>=4){
            pc.arpStatic.put(toks[2],toks[3].replace('-',':'));
            pc.arpDeleted.remove(toks[2]);
            return "";}
        return arp(eng,pc);}
    static String arp(Engine eng,Device pc){
        Iface f=pc.iface("FastEthernet0");
        String ip=f!=null&&f.hasIp()?f.ip:"0.0.0.0";
        ArrayList<String[]> rows=eng.arpTable(pc);
        if(rows.isEmpty())return "No ARP Entries Found";
        StringBuilder b=new StringBuilder();
        b.append("Interface: ").append(ip).append(" --- 0x2\n");
        b.append("  Internet Address      Physical Address      Type\n");
        for(String[] r:rows)
            b.append(String.format("  %-22s%-22s%s\n",r[0],r[1].replace(':','-').toLowerCase(),
                pc.arpStatic.containsKey(r[0])?"static":"dynamic"));
        return b.toString().trim();
    }

    static String nslookup(Project p,Engine eng,Device pc,String[] toks){
        if(toks.length<2)return "Default Server:  "
            +(pc.dns.length()>0?pc.dns:"UnKnown")+"\nAddress:  "
            +(pc.dns.length()>0?pc.dns:"0.0.0.0")
            +"\n\n> (usage: nslookup <host name>)";
        String host=toks[1];
        if(host.matches("[0-9.]+")&&!Ip.valid(host))
            return "*** Can't find "+host+": Invalid IP address\n诊断："+host
                +" 不是合法 IPv4 地址（每段 0-255）";
        if(pc.dns.length()==0)
            return "*** Can't find server address for '"+host+"': No response from server\n"
                +"诊断：未配置 DNS 服务器地址";
        StringBuilder b=new StringBuilder("Server:  "+pc.dns+"\nAddress:  "+pc.dns+"\n\n");
        String ip=eng.resolveHost(pc,host);
        if(ip.length()>0){
            b.append("Non-authoritative answer:\nName:    ").append(host)
             .append("\nAddress:  ").append(ip);
            return b.toString();
        }
        b.append("*** ").append(pc.dns).append(" can't find ").append(host).append(": Non-existent domain\n");
        SimResult pr=eng.ping(pc,pc.dns);
        if(!pr.ok)b.append("诊断：DNS 服务器不可达：").append(pr.reason);
        else{
            Device srv=eng.deviceByIp(pc.dns);
            if(srv==null||srv.type!=DevType.SERVER||!srv.dnsOn)
                b.append("诊断：").append(pc.dns).append(" 上没有开启 DNS 服务");
            else b.append("诊断：").append(srv.name).append(" 没有 ").append(host).append(" 的记录");
        }
        return b.toString();
    }

    static String netstatCmd(Device pc,String[] toks){
        String flags=toks.length>1?toks[1].toLowerCase():"";
        if(flags.contains("r"))return route(pc);
        StringBuilder b=new StringBuilder(netstat(pc));
        if(flags.contains("a")||flags.contains("n")||flags.length()==0){
            for(String row:pc.netConns){
                String[] f=row.split("\\|");
                if(f.length==4)b.append(String.format("\n  %-7s%-23s%-23s%s",
                    f[0],f[1],f[2],f[3]));}}
        if(flags.contains("s"))
            b.append("\n\nIPv4 Statistics\n\n  Packets Received    = ")
             .append(pc.netConns.size()*4)
             .append("\n  Received Packets Discarded = 0\n  Received Packets Delivered = ")
             .append(pc.netConns.size()*4);
        return b.toString();}
    static String netstat(Device pc){
        StringBuilder b=new StringBuilder("Active Connections\n\n");
        b.append("  Proto  Local Address          Foreign Address        State\n");
        if(pc.type==DevType.SERVER){
            if(pc.httpOn)b.append("  TCP    0.0.0.0:80             0.0.0.0:0              LISTENING\n");
            if(pc.mailOn){
                b.append("  TCP    0.0.0.0:25             0.0.0.0:0              LISTENING\n");
                b.append("  TCP    0.0.0.0:110            0.0.0.0:0              LISTENING\n");}
            if(pc.ftpOn)b.append("  TCP    0.0.0.0:21             0.0.0.0:0              LISTENING\n");
            if(pc.dnsOn)b.append("  UDP    0.0.0.0:53             *:*\n");
            if(pc.dhcpServerOn)b.append("  UDP    0.0.0.0:67             *:*\n");
            if(pc.tftpOn)b.append("  UDP    0.0.0.0:69             *:*\n");
            if(pc.aaaOn)b.append("  UDP    0.0.0.0:1812           *:*\n");
        }
        return b.toString().trim();
    }

    static String routeCmd(Device pc,String[] toks){
        String sub=toks.length>1?toks[1].toLowerCase():"print";
        if(sub.equals("add")&&toks.length>=5){
            // route add <net> mask <mask> <gateway>
            String net=toks[2],mask="255.255.255.0",gw=toks[toks.length-1];
            for(int i=3;i<toks.length-1;i++)
                if(toks[i].equalsIgnoreCase("mask"))mask=toks[i+1];
            if(!Ip.valid(net)||!Ip.valid(gw))
                return "The route addition failed: The parameter is incorrect.";
            if(!Ip.validMask(mask))
                return "The route addition failed: The mask "+mask+" is not contiguous（掩码非连续，未添加）.";
            {Iface pf=pc.firstIpIface();
             if(pf==null||!pf.hasIp())
                return "The route addition failed: 本机未配 IP，无法添加路由.";
             if(!Ip.inSubnet(gw,pf.ip,pf.mask))
                return "The route addition failed: 网关 "+gw+" 与本机 "+pf.ip+"/"+Ip.prefixLen(pf.mask)+" 不在同一网段，未添加.";}
            for(RouteCfg r:pc.staticRoutes)
                if(r.net.equals(net)&&r.mask.equals(mask)&&r.nextHop.equals(gw))
                    return "The route addition failed: 该路由已存在（"+net+" mask "+mask+" via "+gw+"），未重复添加.";
            final String fnet=net,fmask=mask;
            pc.staticRoutes.removeIf(r->r.net.equals(fnet)&&r.mask.equals(fmask));
            pc.staticRoutes.add(new RouteCfg(net,mask,gw,""));
            return " OK!";}
        if(sub.equals("delete")&&toks.length>=3){
            pc.staticRoutes.removeIf(r->r.net.equals(toks[2]));
            return " OK!";}
        if(sub.equals("print")||sub.equals("-p"))return route(pc);
        return "Usage: ROUTE PRINT | ROUTE ADD <net> MASK <mask> <gateway>"
            +" | ROUTE DELETE <net>";}
    static String route(Device pc){
        Iface f=pc.iface("FastEthernet0");
        String ip=f!=null&&f.hasIp()?f.ip:"0.0.0.0";
        StringBuilder b=new StringBuilder();
        b.append("===========================================================================\n");
        b.append("Interface List\n");
        b.append("  2...").append(macDash(pc).replace('-',' ')).append(" ......FastEthernet0\n");
        b.append("===========================================================================\n\n");
        b.append("IPv4 Route Table\n");
        b.append("===========================================================================\n");
        b.append("Active Routes:\n");
        b.append("Network Destination        Netmask          Gateway       Interface  Metric\n");
        if(pc.gateway.length()>0&&f!=null&&f.hasIp())
            b.append(String.format("%19s %16s %16s %14s %6d\n","0.0.0.0","0.0.0.0",pc.gateway,ip,25));
        if(f!=null&&f.hasIp()){
            b.append(String.format("%19s %16s %16s %14s %6d\n",
                Ip.network(f.ip,f.mask),f.mask,"On-link",ip,281));
            b.append(String.format("%19s %16s %16s %14s %6d\n",
                f.ip,"255.255.255.255","On-link",ip,281));
            long bc=Ip.parse(Ip.network(f.ip,f.mask))|(~Ip.parse(f.mask)&0xFFFFFFFFL);
            b.append(String.format("%19s %16s %16s %14s %6d\n",
                Ip.fmt(bc),"255.255.255.255","On-link",ip,281));
        }
        for(RouteCfg r:pc.staticRoutes)
            b.append(String.format("%19s %16s %16s %14s %6d\n",r.net,r.mask,r.nextHop,ip,1));
        b.append("===========================================================================\n");
        b.append("Persistent Routes:\n  None");
        return b.toString();
    }

    // Resolve target: IP, device name, or DNS name. Returns "" + sets diag[0].
    static String resolve(Project p,Engine eng,Device pc,String host,String[] diag){
        if(Ip.valid(host))return host;
        Device byName=p.devByName(host);
        if(byName!=null&&byName.firstIpIface()!=null)return byName.firstIpIface().ip;
        String ip=eng.resolveHost(pc,host);
        if(ip.length()>0)return ip;
        Engine.WebResult wr=eng.fetchWeb(pc,host);
        diag[0]=wr.reason;
        return "";
    }

    static String ping(Project p,Engine eng,Device pc,String[] toks,boolean trace){
        String cmd=trace?"tracert":"ping";
        // flags anywhere: -n count / -t continuous / -l size / -w timeout
        int count=4,size=32,maxHops=30;boolean continuous=false;String host=null;
        for(int i=1;i<toks.length;i++){
            String t=toks[i].toLowerCase();
            if(t.equals("-t"))continuous=true;
            else if(t.equals("-n")&&i+1<toks.length&&!trace){
                try{long v=Long.parseLong(toks[++i]);
                    if(v<1||v>4294967295L)throw new NumberFormatException();
                    count=(int)Math.min(100,v);}
                catch(Exception e){return "Bad value for option -n, valid range is from 1 to 4294967295.";}}
            else if(t.equals("-l")&&i+1<toks.length){
                try{size=Math.max(0,Math.min(65500,Integer.parseInt(toks[++i])));}
                catch(Exception e){return "Bad value for option -l, valid range is from 0 to 65500.";}}
            else if(t.equals("-w")&&i+1<toks.length)i++;
            else if(trace&&t.equals("-d")){}
            else if(trace&&t.equals("-h")&&i+1<toks.length){
                try{int v=Integer.parseInt(toks[++i]);
                    if(v<1||v>255)throw new NumberFormatException();maxHops=v;}
                catch(Exception e){return "Bad value for option -h, valid range is from 1 to 255.";}}
            else if(t.startsWith("-"))return "Bad option "+toks[i]+".\n"
                +(trace?"Usage: tracert [-d] [-h maximum_hops] [-w timeout] <destination>"
                       :"Usage: ping [-t] [-n count] [-l size] [-w timeout] <destination>");
            else host=toks[i];}
        if(host==null)return "Usage: "+cmd+" <destination>";
        if(host.matches("[0-9.]+")&&!Ip.valid(host))
            return "Ping request could not find host "+host
                +". Please check the name and try again.\n诊断："+host
                +" 不是合法 IPv4 地址（每段 0-255，如 192.168.1.1），不是 DNS 问题";
        String[] diag={""};
        String dst=resolve(p,eng,pc,host,diag);
        if(dst.length()==0){
            if(trace)return "Unable to resolve target system name "+host+"."
                +(diag[0].length()>0?"\n诊断："+diag[0]:"");
            return "Ping request could not find host "+host
                +". Please check the name and try again."
                +(diag[0].length()>0?"\n诊断："+diag[0]:"");
        }
        SimResult r=eng.ping(pc,dst);
        if(trace)return tracert(dst,r,maxHops);
        if(r.ok){ // ARP relearn + connection record for netstat
            pc.arpDeleted.remove(dst);
            if(pc.gateway.length()>0)pc.arpDeleted.remove(pc.gateway);
            recordConn(pc,"ICMP",localIp(pc),dst,"ECHO");}
        int sent=continuous?10:count;
        StringBuilder b=new StringBuilder();
        b.append("Pinging ").append(dst).append(" with ").append(size)
         .append(" bytes of data:\n");
        if(r.ok){
            int ttl=Math.max(1,64-Math.max(0,r.hops.size()-2));
            for(int i=0;i<sent;i++)
                b.append("Reply from ").append(dst)
                 .append(": bytes=").append(size).append(" time<1ms TTL=").append(ttl).append("\n");
        }else{
            for(int i=0;i<sent;i++)b.append("Request timed out.\n");
        }
        if(continuous)b.append("（-t 持续 ping：模拟显示 10 个回复，真实 Windows 按 Ctrl+C 停止）\n");
        b.append("\nPing statistics for ").append(dst).append(":\n");
        b.append("    Packets: Sent = ").append(sent)
         .append(", Received = ").append(r.ok?sent:0)
         .append(", Lost = ").append(r.ok?0:sent)
         .append(" (").append(r.ok?0:100).append("% loss)");
        if(r.ok)b.append(",\nApproximate round trip times in milli-seconds:\n")
                     .append("    Minimum = 0ms, Maximum = 0ms, Average = 0ms");
        if(!r.ok&&r.reason.length()>0)b.append("\n诊断：").append(r.reason);
        if(r.natInfo.length()>0)b.append("\n").append(r.natInfo);
        return b.toString();
    }

    static String tracert(String dst,SimResult r){return tracert(dst,r,30);}
    static String tracert(String dst,SimResult r,int maxHops){
        StringBuilder b=new StringBuilder();
        b.append("Tracing route to ").append(dst).append(" over a maximum of ")
         .append(maxHops).append(" hops:\n\n");
        int i=1;
        for(int hi=1;hi<r.hops.size();hi++){String h=r.hops.get(hi);
            if(i>maxHops){b.append("\n（已达 -h ").append(maxHops).append(" 跳上限，未到达目标）");return b.toString();}
            b.append(String.format("%3d    <1 ms    <1 ms    <1 ms  %s\n",i++,h));
        }
        if(r.ok)b.append("\nTrace complete.");
        else{
            if(!"return".equals(r.direction))
                b.append(String.format("%3d     *        *        *     Request timed out.\n",i));
            else b.append("\n（去程已到目标，回程在 "
                +r.faultDevice+" 中断）");
            if(r.reason.length()>0)b.append("\n诊断：").append(r.reason);
        }
        return b.toString();
    }

    static String ftpCmd(Project p,Engine eng,Device pc,String[] toks){
        if(toks.length<2)return "Usage: ftp <host>（连接后可用 dir / get <文件> / put <文件> / bye）";
        String host=toks[1];
        String list=eng.ftpList(pc,host);
        if(list.startsWith("ERR:"))return "ftp: connect :"+list.substring(4);
        FTP_SESSIONS.put(pc.id,host);
        recordConn(pc,"TCP",localIp(pc)+":49153",eng.resolveHost(pc,host)+":21","ESTABLISHED");
        return "Connected to "+host+".\n220 YuTracer FTP Service ready.\n"
            +"User (anonymous): logged in.\nftp>（dir / get <文件> / put <文件> / bye）";}
    static String ftpSession(Project p,Engine eng,Device pc,String host,String[] toks){
        String c=toks[0].toLowerCase();
        if(c.equals("bye")||c.equals("quit")||c.equals("exit")){
            FTP_SESSIONS.remove(pc.id);return "221 Goodbye.";}
        if(c.equals("dir")||c.equals("ls")){
            String list=eng.ftpList(pc,host);
            return list.startsWith("ERR:")?list.substring(4):list+"\nftp>";}
        if(c.equals("get")&&toks.length>=2){
            String r=eng.ftpGet(pc,host,toks[1]);
            return (r.startsWith("ERR:")?r.substring(4):r)+"\nftp>";}
        if(c.equals("put")&&toks.length>=2){
            String content=pc.textFiles.get(toks[1]);
            if(content==null)content="（由 "+pc.name+" 上传）\n";
            return eng.ftpPut(pc,host,toks[1],content)+"\nftp>";}
        if(c.equals("help")||c.equals("?"))
            return "dir  get <文件>  put <文件>  bye\nftp>";
        return "Invalid command.\nftp>";}
    static String tftpCmd(Project p,Engine eng,Device pc,String[] toks){
        // tftp [-i] <host> GET|PUT <file>
        ArrayList<String> args=new ArrayList<String>();
        for(int i=1;i<toks.length;i++)if(!toks[i].equalsIgnoreCase("-i"))args.add(toks[i]);
        if(args.size()<3)return "Usage: TFTP [-i] host GET|PUT source [destination]";
        String host=args.get(0),op=args.get(1).toLowerCase(),file=args.get(2);
        if(op.equals("get"))return eng.tftpTransfer(pc,host,file,false,"");
        if(op.equals("put")){
            String content=pc.textFiles.get(file);
            if(content==null)content="（由 "+pc.name+" TFTP 上传）\n";
            return eng.tftpTransfer(pc,host,file,true,content);}
        return "Usage: TFTP [-i] host GET|PUT source [destination]";}
    static String telnetCmd(Project p,Engine eng,Device pc,String[] toks,boolean ssh){
        String name=ssh?"ssh":"telnet";
        if(toks.length<2)return "Usage: "+name+" <host>";
        String host=toks[1];
        int at=host.indexOf('@');if(at>=0)host=host.substring(at+1);
        String ip=eng.resolveHost(pc,host);
        if(ip.length()==0)return name+": Could not resolve hostname "+host;
        SimResult r=eng.ping(pc,ip);
        if(!r.ok)return "Connecting To "+ip+"...Could not open connection to the host"
            +", on port "+(ssh?22:23)+": Connect failed\n诊断："+r.reason;
        Device target=eng.deviceByIp(ip);
        if(target==null||target.isEnd()&&target.type!=DevType.SERVER)
            return "Connecting To "+ip+"...Could not open connection to the host"
                +", on port "+(ssh?22:23)+": Connect failed\n诊断：目标不是路由器/交换机/服务器";
        if(ssh){
            SSH_PENDING.put(pc.id,host);
            return "The authenticity of host '"+host+" ("+ip+")' can't be established.\n"
                +"Warning: Permanently added '"+host+"' (ECDSA) to the list of known hosts.\n"
                +"admin@"+host+"'s password:";}
        Cli cli=new Cli(p,target);
        CLI_SESSIONS.put(pc.id,cli);
        recordConn(pc,"TCP",localIp(pc)+":49154",ip+":23","ESTABLISHED");
        if(target.linePassword.length()>0){cli.awaiting="line";
            return "Trying "+ip+"...\nConnected to "+target.name+".\n"
                +"Escape character is '^]'.\n\nUser Access Verification\n\nPassword:";}
        return "Trying "+ip+"...\nConnected to "+target.name+".\n"
            +"Escape character is '^]'.\n\nUser Access Verification\n\n"+cli.prompt();}
}
