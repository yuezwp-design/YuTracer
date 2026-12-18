package com.yuez.yutracer;
import java.util.*;

// v2.3 built-in MCP-style tools: AI directly operates the simulator.
// Every tool returns a plain result string; failures are returned (not
// thrown) so the model can read the error and retry with fixed params.
class AiTools {
    interface Saver { String save(); }
    interface Host { String op(String name,Map<String,Object> a); }
    Project p; String curLabTitle=""; Saver saver; Host host;
    // v2.5 undo/redo: static because MainActivity creates a fresh
    // AiTools per tool call; snapshots are full project JSON.
    static final ArrayList<String> UNDO=new ArrayList<String>();
    // D1: CLI session per project+device across run_cli calls
    static final HashMap<String,Cli.Session> CLI_SESSIONS=new HashMap<String,Cli.Session>();
    static void resetCliSessions(){CLI_SESSIONS.clear();
        PcCmd.CLI_SESSIONS.clear();PcCmd.FTP_SESSIONS.clear();
        PcCmd.SSH_PENDING.clear();PcCmd.exited=false;}
    // Project switch: undo/snapshots/sessions belong to the old
    // project and must never restore into / mutate the new one.
    static void resetProjectState(){
        UNDO.clear();REDO.clear();SNAPSHOTS.clear();
        CHANGE_LOG.clear();CHANGE_LOG_DROPPED=0;resetCliSessions();}
    static final ArrayList<String> REDO=new ArrayList<String>();
    static final java.util.HashSet<String> MUTATING=new java.util.HashSet<String>(
        java.util.Arrays.asList("run_cli","add_device","remove_device","add_link",
        "remove_link","set_pc_ip","move_device","rename_device","copy_device",
        "add_note","remove_note","clear_canvas","set_interface","pc_cmd",
        "set_pc_dhcp","server_service","build_topology","auto_layout",
        "snapshot_restore"
        ));
    void snapshot(){
        UNDO.add(Json.projectToJson(p));
        if(UNDO.size()>50)UNDO.remove(0);
        REDO.clear();}
    void restore(String json){
        Project np=Json.projectFromJson(json);
        p.name=np.name;p.devices=np.devices;p.links=np.links;p.nextId=np.nextId;
        p.notes=np.notes;p.showGrid=np.showGrid;p.shapes=np.shapes;
        p.pdus=np.pdus;p.scenarioCount=np.scenarioCount;p.curScenario=np.curScenario;}
    AiTools(Project p,String curLabTitle,Saver saver){
        this.p=p;this.curLabTitle=curLabTitle==null?"":curLabTitle;this.saver=saver;}
    static boolean isHostTool(String n){
        return n.equals("fit_view")||n.equals("send_pdu")||n.equals("sim_step")
            ||n.equals("open_lab")||n.equals("reset_lab")||n.equals("list_projects")
            ||n.equals("open_project")||n.equals("save_project_as")
            ||n.equals("export_project")||n.equals("import_project")
            ||n.equals("delete_project")||n.equals("get_settings")
            ||n.equals("set_setting")||n.equals("select_device")
            ||n.equals("open_device_page")
            ;}

    Device need(String name){
        if(name==null||name.trim().length()==0)
            throw new IllegalArgumentException(
                "缺少参数 device（设备名，如 R1/PC0），当前设备："+deviceNames());
        Device d=p.devByName(name);
        if(d==null)throw new IllegalArgumentException(
            "找不到设备「"+name+"」，当前设备："+deviceNames());
        return d;
    }
    // v2.8 snapshots + change log (static: AiTools is recreated per call)
    static final LinkedHashMap<String,String[]> SNAPSHOTS=new LinkedHashMap<String,String[]>();
    static final ArrayList<String> CHANGE_LOG=new ArrayList<String>();
    static int CHANGE_LOG_DROPPED=0;
    static String LAST_RESTORE="";
    // D4: snapshots persist across process death (host saves this
    // blob to a file; one entry per line name\u0001time\u0001json)
    static String snapshotsToText(){
        StringBuilder b=new StringBuilder();
        for(Map.Entry<String,String[]> e:SNAPSHOTS.entrySet()){
            if(b.length()>0)b.append("\n");
            b.append(e.getKey().replace("\n"," ").replace("\u0001"," "))
             .append("\u0001").append(e.getValue()[1])
             .append("\u0001").append(e.getValue()[0].replace("\n"," "));}
        return b.toString();}
    static int snapshotsFromText(String s){
        if(s==null||s.trim().length()==0)return 0;
        int n=0;
        for(String line:s.split("\n")){
            String[] p=line.split("\u0001",3);
            if(p.length<3||p[0].length()==0)continue;
            try{Json.projectFromJson(p[2]);}catch(Exception e){continue;}
            SNAPSHOTS.put(p[0],new String[]{p[2],p[1]});n++;}
        while(SNAPSHOTS.size()>20){
            String first=SNAPSHOTS.keySet().iterator().next();
            SNAPSHOTS.remove(first);}
        return n;}
    static String envelope(boolean ok,String dataJson,String message,
                           ArrayList<String> warnings,String errorCode){
        StringBuilder b=new StringBuilder();
        b.append("{\"ok\":").append(ok)
         .append(",\"data\":").append(dataJson==null?"{}":dataJson)
         .append(",\"message\":").append(Json.q(message==null?"":message))
         .append(",\"warnings\":[");
        if(warnings!=null)for(int i=0;i<warnings.size();i++){
            if(i>0)b.append(",");b.append(Json.q(warnings.get(i)));}
        b.append("],\"error_code\":")
         .append(errorCode==null||errorCode.length()==0?"null":Json.q(errorCode))
         .append("}");
        return b.toString();}
    static String errCode(String msg){return errCode("",msg);}
    // D8 classify by failure kind, never by a loose keyword: an ACL
    // deny is not a permission refusal, a DHCP *config* error is not
    // a DHCP acquisition failure.
    static String errCode(String tool,String msg){
        if(msg.contains("缺少参数")||msg.endsWith("为空")
            ||msg.contains("command 为空")||msg.contains("dst 为空"))
            return "MISSING_PARAM";
        if(msg.contains("找不到设备")||msg.contains("设备不存在")
            ||msg.contains("找不到快照")||msg.contains("找不到实验")
            ||msg.contains("找不到含"))return "DEVICE_NOT_FOUND";
        if(msg.contains("没有接口")||msg.contains("没有端口")
            ||msg.contains("接口不存在"))return "INTERFACE_NOT_FOUND";
        if(msg.contains("未知工具"))return "UNKNOWN_TOOL";
        if(msg.contains("DHCP 获取失败")||msg.contains("DHCP 分配失败")
            ||msg.contains("DHCP 失败："))return "DHCP_FAILED";
        if(msg.startsWith("已拒绝")||msg.contains("权限不足")
            ||msg.contains("只读权限"))return "PERMISSION_DENIED";
        if(msg.contains("ACL 拦截")||msg.contains("ACL 拒绝")
            ||msg.contains("ACL deny")||msg.contains("access-list deny"))
            return "ACL_DENIED";
        if(msg.contains("Request timed out")||msg.contains("Connect failed")
            ||msg.contains("could not find host")||msg.contains("Can't find")
            ||msg.contains("Destination host unreachable"))
            return "SIM_FAILED";
        if(msg.contains("已存在")||msg.contains("已被占用")
            ||msg.contains("没有空闲")||msg.contains("没有可撤销")
            ||msg.contains("没有可重做"))return "STATE_CONFLICT";
        if(msg.contains("不合法")||msg.contains("格式错误")
            ||msg.contains("必须是")||msg.contains("应为")
            ||msg.contains("不在同一网段")||msg.contains("is not recognized")
            ||msg.contains("Bad value")||msg.contains("Bad option")
            ||msg.startsWith("Usage:")||msg.contains("Invalid command"))
            return "INVALID_PARAM";
        if(msg.contains("不是终端")||msg.contains("不是服务器")
            ||msg.contains("没有 IOS CLI"))return "WRONG_DEVICE_TYPE";
        return "TOOL_ERROR";}
    // Unified envelope for every tool: {ok,data,message,warnings,error_code}.
    // Mutating tools report data.applied by real state diff, so a fake
    // success (ok but nothing changed) is visible as applied:false.
    String execute(String name,Map<String,Object> a){
        boolean mutating=MUTATING.contains(name);
        String before=mutating?Json.projectToJson(p):null;
        String raw=executeInner(name,a);
        if(raw!=null&&raw.startsWith("\u0001")){
            String env=raw.substring(1);
            // QC8: top-level ok only (lines[] may contain ok:true
            // even when the envelope failed)
            logChange(name,a,env.startsWith("{\"ok\":true"),
                env.contains("\"applied\":true"));
            return env;}
        String msg=raw==null?"":raw;
        boolean ok=!msg.startsWith("错误")&&!msg.startsWith("已拒绝")
            &&!msg.contains("is not recognized")
            &&!msg.startsWith("Bad value")&&!msg.startsWith("Bad option")
            &&!msg.startsWith("Usage:")&&!msg.startsWith("Invalid command")
            &&!msg.contains("The route addition failed")
            &&!msg.contains("Could not resolve hostname")
            &&!msg.contains("Unable to resolve target");
        // D-3: a failed write (e.g. ipconfig /renew DHCP failure,
        // state fell back to APIPA) is ok=false/applied=false;
        // state_changed separately reports the fallback mutation.
        if(name.equals("pc_cmd")&&msg.contains("DHCP 获取失败"))ok=false;
        // D10: pc_cmd failure output must not report ok=true
        if(name.equals("pc_cmd")&&(msg.contains("Request timed out")
                ||msg.contains("Can't find")||msg.contains("Connect failed")
                ||msg.contains("could not find host")
                ||msg.contains("Destination host unreachable")
                ||msg.contains("General failure")))ok=false;
        ArrayList<String> warnings=new ArrayList<String>();
        String data="{}";
        if(isHostTool(name)){
            boolean hostMutating=name.equals("open_lab")||name.equals("reset_lab")
                ||name.equals("open_project")||name.equals("import_project")
                ||name.equals("delete_project")||name.equals("save_project_as")
                ||name.equals("export_project")||name.equals("send_pdu")
                ||name.equals("select_device")||name.equals("set_setting");
            data="{\"applied\":"+(ok&&hostMutating)
                +",\"host\":true}";}
        if(mutating){
            boolean changed=!Json.projectToJson(p).equals(before);
            boolean applied=ok&&changed;
            boolean readonly=isReadonlyCall(name,a);
            if(readonly)applied=false;
            data="{\"applied\":"+applied+",\"readonly\":"+readonly
                +",\"state_changed\":"+changed+"}";
            if(ok&&!applied&&!readonly)warnings.add("命令已执行但状态未发生变化（applied:false），请核对是否真生效");
            if(!ok&&changed)warnings.add("操作未达成预期（applied:false），但状态已变化（如 DHCP 失败落 APIPA），以 message 为准");
            logChange(name,a,ok,applied);}
        return envelope(ok,data,msg,warnings,ok?"":errCode(name,msg));}
    static boolean isReadonlyCall(String name,Map<String,Object> a){
        if(name.equals("pc_cmd")){
            String c=AiCore.arg(a,"command").trim().toLowerCase();
            if(c.startsWith("ipconfig"))
                return !(c.contains("/release")||c.contains("/renew"));
            if(c.startsWith("arp"))return !(c.contains("-d")||c.contains("-s")||c.contains("/d"));
            if(c.startsWith("route"))return c.startsWith("route print")||c.equals("route");
            return c.startsWith("ping")||c.startsWith("tracert")||c.startsWith("traceroute")
                ||c.startsWith("nslookup")||c.startsWith("netstat")||c.startsWith("help")
                ||c.equals("hostname")||c.equals("cls")||c.startsWith("telnet")
                ||c.startsWith("ssh")||c.equals("exit");}
        if(name.equals("run_cli")){
            for(String line:AiCore.arg(a,"commands").split("\n")){
                String c=line.trim().toLowerCase();
                if(c.length()==0||c.startsWith("!"))continue;
                if(!(c.startsWith("show")||c.startsWith("sh ")||c.equals("sh")
                    ||c.startsWith("ping")||c.startsWith("traceroute")
                    ||c.startsWith("do show")||c.equals("?")||c.equals("enable")||c.equals("en")
                    ||c.equals("disable")||c.equals("exit")||c.equals("end")))return false;}
            return true;}
        return false;}
    void logChange(String name,Map<String,Object> a,boolean ok,boolean applied){
        if(!MUTATING.contains(name)&&!name.equals("run_cli"))return;
        String dev=AiCore.arg(a,"device");
        String detail=AiCore.arg(a,"commands");
        if(detail.length()==0)detail=AiCore.arg(a,"command");
        if(detail.length()==0&&a!=null&&!a.isEmpty()){
            StringBuilder sb=new StringBuilder();
            for(Map.Entry<String,Object> e:a.entrySet()){
                if(sb.length()>0)sb.append(" ");
                sb.append(e.getKey()).append("=").append(e.getValue());}
            detail=sb.toString();}
        detail=detail.replace("\n"," ; ");
        detail=detail.replaceAll("(?i)([\\w-]*(?:password|secret|api[-_]?key|token|community|pre-shared-key)[\\w-]*)(\\s*=\\s*|\\s+)\\S+","$1$2***");
        if(detail.length()>160)detail=detail.substring(0,160)+"…";
        boolean dry=boolArg(a,"dry_run",false)||"dry_run".equals(AiCore.arg(a,"mode"));
        String tag=dry?" [dry_run 预演]":(!ok?" [失败/被拒]":"");
        CHANGE_LOG.add(new java.text.SimpleDateFormat("HH:mm:ss")
            .format(new java.util.Date())+" "+name
            +(dev.length()>0?" "+dev:"")+" ok="+ok+" applied="+applied+tag
            +(detail.length()>0?" | "+detail:""));
        while(CHANGE_LOG.size()>100){CHANGE_LOG.remove(0);CHANGE_LOG_DROPPED++;}}
    String deviceNames(){
        ArrayList<String> n=new ArrayList<String>();
        for(Device d:p.devices)n.add(d.name);
        return AiCore.join(n,", ");
    }
    String executeInner(String name,Map<String,Object> a){
        try{
            if(name.equals("undo")){
                if(UNDO.isEmpty())return "错误：没有可撤销的 AI 操作";
                REDO.add(Json.projectToJson(p));
                restore(UNDO.remove(UNDO.size()-1));resetCliSessions();
                return "已撤销上一步。当前拓扑：\n"+AiCore.topologySummary(p);}
            if(name.equals("redo")){
                if(REDO.isEmpty())return "错误：没有可重做的操作";
                UNDO.add(Json.projectToJson(p));
                restore(REDO.remove(REDO.size()-1));resetCliSessions();
                return "已重做。当前拓扑：\n"+AiCore.topologySummary(p);}
            if(MUTATING.contains(name))snapshot();
            if(name.equals("get_topology"))return AiCore.topologySummary(p);
            if(name.equals("get_device_config"))
                return AiCore.deviceConfig(p,need(AiCore.arg(a,"device")));
            if(name.equals("run_cli"))return runCli(a);
            if(name.equals("ping_test"))return pingTest(a,false);
            if(name.equals("traceroute_test"))return pingTest(a,true);
            if(name.equals("check_lab"))return checkLab(a);
            if(name.equals("add_device"))return addDevice(a);
            if(name.equals("remove_device")){
                Device d=need(AiCore.arg(a,"device"));
                p.removeDevice(d.id);
                return "已删除设备 "+d.name+" 及其连线。当前拓扑：\n"+AiCore.topologySummary(p);}
            if(name.equals("add_link"))return addLink(a);
            if(name.equals("remove_link"))return removeLink(a);
            if(name.equals("set_pc_ip"))return setPcIp(a);
            if(name.equals("save_project"))
                return saver!=null?saver.save():"保存不可用";
            if(isHostTool(name))
                return host!=null?host.op(name,a):"错误：该工具在当前界面不可用";
            if(name.equals("move_device")){
                Device d=need(AiCore.arg(a,"device"));
                d.x=(float)numArg(a,"x",d.x);d.y=(float)numArg(a,"y",d.y);
                return "已移动 "+d.name+" 到 ("+(int)d.x+","+(int)d.y+")。";}
            if(name.equals("rename_device")){
                Device d=need(AiCore.arg(a,"device"));
                String nn=AiCore.arg(a,"name");
                if(nn.length()==0)return "错误：新名为空";
                if(p.devByName(nn)!=null&&p.devByName(nn)!=d)
                    return "错误：设备名「"+nn+"」已存在";
                String old=d.name;d.name=nn;d.defaultName=nn;
                return "已重命名 "+old+" -> "+nn+"。";}
            if(name.equals("copy_device")){
                Device d=need(AiCore.arg(a,"device"));
                String nn=d.name+"副本";int k=2;
                while(p.devByName(nn)!=null)nn=d.name+"副本"+(k++);
                Device c=d.copy(p.nextId++,nn);p.devices.add(c);
                return "已复制 "+d.name+" 为 "+nn+"（含配置，连线未复制）。";}
            if(name.equals("add_note")){
                String t=AiCore.arg(a,"text");
                if(t.length()==0)return "错误：注释文字为空";
                p.notes.add(new Note(p.nextId++,t,220+p.notes.size()*30,160));
                return "已添加注释「"+t+"」。";}
            if(name.equals("remove_note")){
                String t=AiCore.arg(a,"text");
                if(t.length()==0)return "错误：text 为空，未删除任何注释";
                Note f=null;
                for(Note n:p.notes)if(n.text.contains(t))f=n;
                if(f==null)return "错误：找不到含「"+t+"」的注释";
                p.notes.remove(f);return "已删除注释「"+f.text+"」。";}
            if(name.equals("clear_canvas")){
                int n=p.devices.size();
                p.devices.clear();p.links.clear();p.notes.clear();
                p.shapes.clear();p.pdus.clear();resetCliSessions();
                return "已清空画布（删除 "+n+" 台设备及全部连线/注释）。";}
            if(name.equals("set_interface"))return setInterface(a);
            if(name.equals("pc_cmd")){
                Device d=need(AiCore.arg(a,"device"));
                if(!d.isEnd())return "错误："+d.name+" 不是终端，路由器/交换机用 run_cli";
                String cmd=AiCore.arg(a,"command");
                if(cmd.length()==0)return "错误：command 为空";
                return PcCmd.exec(p,d,cmd);}
            if(name.equals("set_pc_dhcp")){
                Device d=need(AiCore.arg(a,"device"));
                if(!d.isEnd())return "错误："+d.name+" 不是终端设备";
                d.pcMode="dhcp";
                Iface f=d.iface("FastEthernet0");
                String oldIp=f!=null?f.ip:"",oldMask=f!=null?f.mask:"";
                String oldGw=d.gateway,oldDns=d.dns;
                if(f!=null){f.ip="";f.mask="";}
                String r=new Engine(p).dhcpRequest(d);
                if(r.contains("获取成功")&&f!=null&&f.hasIp())
                    return r+" 当前 IP="+f.ip+" 网关="+d.gateway+" DNS="+d.dns;
                if(f!=null){f.ip=oldIp;f.mask=oldMask;}
                d.gateway=oldGw;d.dns=oldDns;
                // D-2: restored address is static again, mode must
                // not stay dhcp over a manually restored address
                d.pcMode=oldIp.length()>0?"static":"dhcp";
                if(oldIp.length()==0){d.gateway="";d.dns="";
                    if(f!=null){f.ip="169.254."+(d.id%250+2)
                    +"."+(d.id*7%250+2);f.mask="255.255.0.0";}}
                return "错误：DHCP 分配失败："+r
                    +(oldIp.length()>0?"（已恢复原静态 IP "+oldIp+"，模式=static）"
                        :"（无原地址，已落 APIPA，模式=dhcp）");}
            if(name.equals("server_service"))return serverService(a);
            if(name.equals("list_labs")){
                StringBuilder b=new StringBuilder("全部实验：\n");
                for(Lab l:Labs.allLabs())
                    b.append("- ").append(l.title).append("（").append(l.chapter)
                     .append(l.course?"，课程作业":"").append("）\n");
                return b.toString().trim();}
            if(name.equals("quiz_state")){
                String q=AiCore.arg(a,"lab");
                if(q.length()==0)q=curLabTitle;
                if(q.length()==0)return "错误：未指定实验且当前没有打开实验";
                Lab lab=null;
                for(Lab l:Labs.allLabs())
                    if(l.title.equals(q)||l.id.equals(q)||l.title.contains(q)){lab=l;break;}
                if(lab==null)return "错误：找不到实验「"+q+"」";
                if(lab.quiz.isEmpty())return "实验「"+lab.title+"」没有知识自测题。";
                return "实验「"+lab.title+"」自测共 "+lab.quiz.size()+" 题，"
                    +(Labs.quizPassedIds.contains(lab.id)?"已全部答对。":"尚未全部答对。");}
            if(name.equals("subnet_calc"))return subnetCalc(a);
            if(name.equals("build_topology"))return buildTopology(a);
            if(name.equals("auto_layout"))return autoLayout();
            if(name.equals("screenshot_topology"))return screenshotTopology();
            if(name.equals("snapshot_create"))return snapshotCreate(a);
            if(name.equals("snapshot_list"))return snapshotList();
            if(name.equals("snapshot_restore"))return snapshotRestore(a);
            if(name.equals("get_config_diff"))return configDiff(a);
            if(name.equals("verify_routing"))return verifyRouting(a);
            if(name.equals("verify_vlan"))return verifyVlan();
            if(name.equals("ping_matrix"))return pingMatrix();
            if(name.equals("verify_all"))return verifyAll(a);
            if(name.equals("list_interfaces"))return listInterfaces(a);
            if(name.equals("list_commands"))return listCommands(a);
            if(name.equals("get_ospf_neighbors"))return ospfNeighbors(a);
            if(name.equals("get_services"))return getServices(a);
            if(name.equals("get_change_log"))return changeLog();
            if(name.equals("sim_run"))return simRun(a);
            if(name.equals("check_goal"))return checkGoal(a);
            if(name.equals("get_routing_table"))return routingTable(a);
            return "错误：未知工具 "+name;
        }catch(Exception e){
            return "错误："+(e.getMessage()==null?e.toString():e.getMessage());
        }
    }
    String runCli(Map<String,Object> a){
        Device d=need(AiCore.arg(a,"device"));
        if(d.isEnd())return "错误："+d.name+" 是终端设备，没有 IOS CLI；"
            +"配 IP 用 set_pc_ip，测试用 ping_test。";
        String cmds=AiCore.arg(a,"commands");
        if(cmds.length()==0)return "错误：缺少参数 commands（要下发的 IOS 命令，多行用换行分隔）";
        boolean dry=boolArg(a,"dry_run",false);
        boolean stopOnError=boolArg(a,"stop_on_error",false)
            ||"stop_on_error".equals(AiCore.arg(a,"mode"));
        if("dry_run".equals(AiCore.arg(a,"mode")))dry=true;
        Project work=dry?Json.projectFromJson(Json.projectToJson(p)):p;
        Device wd=dry?work.devByName(d.name):d;
        String beforeJson=Json.projectToJson(p);
        Cli cli=new Cli(work,wd);
        String sessKey=System.identityHashCode(p)+":"+d.id+":"+d.name;
        cli.restoreSession(CLI_SESSIONS.get(sessKey));
        StringBuilder out=new StringBuilder(dry?"[dry_run 预演：以下为隔离副本结果，未应用到真实拓扑，show 输出也是预演状态]\n":"");
        StringBuilder lines=new StringBuilder("[");
        boolean first=true,anyError=false,stopped=false;int skipped=0,okLines=0;
        boolean anyWarning=false;
        for(String line:cmds.split("\n")){
            String c=line.trim();
            if(c.length()==0||c.startsWith("!"))continue;
            if(stopped){skipped++;continue;}
            String prompt=cli.prompt();
            String r=cli.exec(c);
            // D8 structured line semantics: query-empty and syslog
            // lines are not CLI errors; %Warning is written-but-not-
            // effective; CLI ping/traceroute failure is SIM_FAILED.
            String severity="ok",lineCode="";boolean effective=true;
            boolean queryEmpty=r.contains("% Network not in table")
                ||r.contains("not found in current VLAN database")
                ||r.contains("is not enabled")||r.contains("is not present");
            boolean syslog=r.startsWith("%LINK-")||r.startsWith("%LINEPROTO-")
                ||r.startsWith("%SYS-")||r.startsWith("%SW_VLAN-");
            boolean simFail=r.contains("Success rate is 0 percent")
                ||(c.toLowerCase().startsWith("traceroute")
                    &&r.contains("* * *"));
            if(simFail){severity="error";lineCode="SIM_FAILED";effective=false;}
            else if(r.startsWith("%Warning")){severity="warning";
                lineCode="CLI_WARNING";effective=false;anyWarning=true;}
            else if(queryEmpty){severity="query-empty";
                lineCode="QUERY_EMPTY";effective=false;}
            else if(syslog){severity="ok";}
            else if(r.startsWith("% ")){severity="error";effective=false;
                lineCode=r.contains("Incomplete")?"CLI_INCOMPLETE"
                    :r.contains("Ambiguous")?"CLI_AMBIGUOUS"
                    :r.contains("Invalid interface")?"INTERFACE_NOT_FOUND"
                    :r.contains("does not exist")||r.contains("不存在")
                        ?"NOT_FOUND":"CLI_INVALID_INPUT";}
            boolean lineOk=!severity.equals("error");
            if(!lineOk)anyError=true;else okLines++;
            out.append(prompt).append(c).append("\n");
            if(r.length()>0)out.append(r).append("\n");
            if(!first)lines.append(",");first=false;
            lines.append("{\"command\":").append(Json.q(c))
                 .append(",\"ok\":").append(lineOk)
                 .append(",\"severity\":").append(Json.q(severity))
                 .append(",\"effective\":").append(effective)
                 .append(",\"error_code\":")
                 .append(lineCode.length()>0?Json.q(lineCode):"null")
                 .append(",\"output\":").append(Json.q(r)).append("}");
            if(!lineOk&&stopOnError)stopped=true;
        }
        lines.append("]");
        if(!dry)CLI_SESSIONS.put(sessKey,cli.saveSession());
        boolean applied=!dry&&!Json.projectToJson(p).equals(beforeJson);
        ArrayList<String> warnings=new ArrayList<String>();
        if(dry)warnings.add("dry_run 预演，未应用到真实拓扑（applied:false）");
        if(stopped)warnings.add("stop_on_error：已在第一条失败命令处停止，后续命令未执行");
        if(anyWarning)warnings.add("有命令已写入但未生效（severity=warning/effective=false），请看 lines 逐行结果");
        boolean readonly=isReadonlyCall("run_cli",a);
        if(!dry&&!anyError&&!applied&&!readonly)
            warnings.add("命令无报错但状态未变化（applied:false），多为重复配置");
        if(anyError&&applied)
            warnings.add("部分命令已应用、部分失败（applied:true 表示已有改动生效），请看 lines 逐行结果");
        boolean partial=okLines>0&&(anyError||skipped>0);
        String data="{\"applied\":"+applied+",\"partial\":"+partial+",\"dry_run\":"+dry
            +",\"stop_on_error\":"+stopOnError+",\"stopped\":"+stopped+",\"skipped\":"+skipped+",\"readonly\":"+readonly
            +",\"mode\":"+Json.q(cli.mode)+",\"prompt\":"+Json.q(cli.prompt())+",\"lines\":"+lines+"}";
        return "\u0001"+envelope(!anyError,data,out.toString().trim(),warnings,
            anyError?"CLI_ERROR":"");
    }
    String resolveDstIp(String dst){
        if(Ip.valid(dst))return dst;
        Device d=p.devByName(dst);
        if(d!=null){Iface f=d.firstIpIface();if(f!=null)return f.ip;
            throw new IllegalArgumentException("设备 "+dst+" 还没有 IP");}
        // DNS name via any end device is handled by ping caller fallback
        return dst;
    }
    String pingTest(Map<String,Object> a,boolean trace){
        Device src=need(AiCore.arg(a,"src"));
        String dst=AiCore.arg(a,"dst");
        if(dst.length()==0)return "错误：dst 为空";
        // QC9: unknown device name != IP format error
        if(!Ip.valid(dst)&&p.devByName(dst)==null&&!dst.contains("."))
            return "\u0001"+envelope(false,"{\"applied\":false,\"readonly\":true}",
                "错误：设备 "+dst+" 不存在（可用设备："+deviceNames()+"）",
                null,"DEVICE_NOT_FOUND");
        String ip;
        try{ip=resolveDstIp(dst);}catch(IllegalArgumentException ex){
            return "\u0001"+envelope(false,"{\"applied\":false,\"readonly\":true}",
                "错误："+ex.getMessage(),null,"DEVICE_NOT_FOUND");}
        Engine e=new Engine(p);
        SimResult r=e.ping(src,ip);
        StringBuilder b=new StringBuilder();
        b.append(trace?"traceroute ":"ping ").append(src.name).append(" -> ")
         .append(dst).append(ip.equals(dst)?"":" ("+ip+")").append("：")
         .append(r.ok?"通":"不通").append("\n");
        if(trace){
            int hop=1;
            for(int i=1;i<r.hops.size();i++)
                b.append(" ").append(hop++).append("  ").append(r.hops.get(i)).append("\n");
            if(!r.ok&&!"return".equals(r.direction))
                b.append(" *  请求超时（断点设备 "
                    +(r.faultDevice.length()>0?r.faultDevice:"未知")+"，见下）\n");
            else if(!r.ok)b.append("（去程已到 "+dst+"，回程在 "
                +r.faultDevice+" 中断，断点见下）\n");
        }else if(!r.hops.isEmpty())
            b.append("路径：").append(Labs.joinHops(r.hops)).append("\n");
        if(!r.ok)b.append("断点：").append(r.reason).append("\n");
        if(r.natInfo!=null&&r.natInfo.length()>0)b.append(r.natInfo).append("\n");
        // QC14: same ok semantics as sim_run (fail => ok:false)
        return "\u0001"+envelope(r.ok,
            "{\"applied\":false,\"readonly\":true,\"ok_count\":"+(r.ok?1:0)
            +",\"total\":1,\"fault_device\":"+Json.q(r.faultDevice)
            +",\"fault_interface\":"+Json.q(r.faultIface)
            +",\"fault_code\":"+Json.q(r.faultCode)
            +",\"direction\":"+Json.q(r.direction)
            +",\"reached_destination\":"+r.reachedDestination+"}",
            b.toString().trim(),null,r.ok?"":"SIM_FAILED");
    }
    String checkLab(Map<String,Object> a){
        String q=AiCore.arg(a,"lab");
        if(q.length()==0)q=curLabTitle;
        if(q.length()==0)return "\u0001"+envelope(false,
            "{\"status\":\"unchecked\",\"checked\":false}",
            "错误：未指定实验且当前没有打开实验，未检查",null,"LAB_NOT_FOUND");
        Lab lab=null;
        for(Lab l:Labs.allLabs())
            if(l.title.equals(q)||l.id.equals(q)||l.title.contains(q)){lab=l;break;}
        if(lab==null)return "\u0001"+envelope(false,
            "{\"status\":\"unchecked\",\"checked\":false}",
            "错误：找不到实验「"+q+"」"
            +(curLabTitle.length()==0?"（当前没有打开实验，请指定 lab 标题）":""),
            null,"LAB_NOT_FOUND");
        if(!Labs.isLabProject(lab,p))
            return "\u0001"+envelope(false,
            "{\"status\":\"unchecked\",\"checked\":false,\"lab\":"+Json.q(lab.title)+"}",
            "当前打开的不是「"+lab.title+"」的拓扑（项目名/预置设备不符），"
                +"无法检查（status=unchecked，未检查不等于未完成）。请先在实验页打开本实验拓扑。",
            null,"UNCHECKED");
        ArrayList<String[]> rows=Labs.checkResults(lab,p);
        int done=0;StringBuilder b=new StringBuilder();
        b.append("实验「").append(lab.title).append("」检查：\n");
        for(String[] r:rows){
            boolean ok=r[1].equals("1");if(ok)done++;
            b.append(ok?"✓ ":"✗ ").append(r[0]).append("\n  ").append(r[2]).append("\n");
        }
        b.append("完成度 ").append(done).append("/").append(rows.size());
        boolean allDone=done==rows.size()&&rows.size()>0;
        return "\u0001"+envelope(allDone,
            "{\"status\":\"checked\",\"checked\":true,\"done\":"+done
            +",\"total\":"+rows.size()+"}",
            b.toString(),null,allDone?"":"LAB_INCOMPLETE");
    }
    DevType parseType(String type){
        if(type.equals("router"))return DevType.ROUTER;
        if(type.equals("switch"))return DevType.SWITCH;
        if(type.equals("pc"))return DevType.PC;
        if(type.equals("laptop"))return DevType.LAPTOP;
        if(type.equals("server"))return DevType.SERVER;
        if(type.equals("hub"))return DevType.HUB;
        if(type.equals("wireless"))return DevType.WIRELESS;
        if(type.equals("asa")||type.equals("firewall"))return DevType.ASA;
        if(type.equals("cloud"))return DevType.CLOUD;
        if(type.equals("access_point")||type.equals("ap")||type.equals("accesspoint"))return DevType.AP;
        return null;}
    float[] autoSlot(){
        for(int row=0;row<20;row++)for(int col=0;col<4;col++){
            float x=180+col*210,y=200+row*220;boolean free=true;
            for(Device d:p.devices)
                if(Math.abs(d.x-x)<150&&Math.abs(d.y-y)<150){free=false;break;}
            if(free)return new float[]{x,y};}
        return new float[]{180,200+p.devices.size()*60};}
    String addDevice(Map<String,Object> a){
        String type=AiCore.arg(a,"type").toLowerCase();
        DevType t=parseType(type);
        if(t==null)return "错误：type 必须是 router/switch/pc/laptop/server/hub/wireless/asa/cloud/access_point，收到「"+type+"」";
        String model=AiCore.arg(a,"model");
        if(model.length()>0&&!Device.validModel(t,model)){
            StringBuilder ms=new StringBuilder();
            for(String m:Device.modelsFor(t)){if(ms.length()>0)ms.append("/");ms.append(m);}
            return "错误：型号「"+model+"」不合法（"+AiCore.typeCn(t)+"可用型号："+ms
                +"），未添加设备。型号决定接口，如 1841 只有 2 个 FastEthernet、3560-24PS 为三层、2960-24TT 为二层。";}
        String name=AiCore.arg(a,"name");
        if(name.length()>0&&p.devByName(name)!=null)
            return "错误：设备名「"+name+"」已存在，换一个或不填自动命名";
        float[] slot=autoSlot();
        float x=(float)numArg(a,"x",slot[0]),y=(float)numArg(a,"y",slot[1]);
        Device d=p.add(t,x,y);
        if(name.length()>0){d.name=name;d.defaultName=name;}
        if(model.length()>0)d.applyModel(model);
        return "已添加 "+d.name+"（id="+d.id+"，"+AiCore.typeCn(t)+" "+d.model()
            +"，位置 ("+(int)d.x+","+(int)d.y+")）。";
    }
    String buildTopology(Map<String,Object> a){
        Object devsObj=a.get("devices");
        if(!(devsObj instanceof List)||((List<?>)devsObj).isEmpty())
            return "错误：devices 必须是非空数组，如 [{\"type\":\"router\",\"name\":\"R1\"}]";
        boolean clear=boolArg(a,"clear",false);
        // Validate the whole batch BEFORE clearing/mutating, so a
        // bad entry never destroys the existing topology.
        java.util.HashSet<String> batchNames=new java.util.HashSet<String>();
        for(Object o:(List<?>)devsObj){
            if(!(o instanceof Map))return "错误：devices 条目必须是对象，未修改拓扑";
            Map<String,Object> m=Json.map(o);
            String type=AiCore.arg(m,"type").toLowerCase();
            DevType t=parseType(type);
            if(t==null)return "错误：type「"+type+"」不合法，未修改拓扑";
            String model=AiCore.arg(m,"model");
            if(model.length()>0&&!Device.validModel(t,model))
                return "错误：型号「"+model+"」不合法，未修改拓扑";
            String name=AiCore.arg(m,"name");
            if(name.length()>0){
                if(!batchNames.add(name.toLowerCase()))
                    return "错误：设备名「"+name+"」在批次内重复，未修改拓扑";
                if(!clear&&p.devByName(name)!=null)
                    return "错误：设备名「"+name+"」已存在，未修改拓扑";}}
        Object linksObj=a.get("links");
        if(linksObj!=null&&!(linksObj instanceof List))
            return "错误：links 必须是数组，未修改拓扑";
        if(linksObj instanceof List)for(Object o:(List<?>)linksObj){
            if(!(o instanceof Map))return "错误：links 条目必须是对象，未修改拓扑";
            Map<String,Object> m=Json.map(o);
            for(String k:new String[]{"a","b"}){
                String n=AiCore.arg(m,k);
                if(n.length()==0)return "错误：links 条目缺少 "+k+"，未修改拓扑";
                boolean known=batchNames.contains(n.toLowerCase())
                    ||(!clear&&p.devByName(n)!=null);
                if(!known)return "错误：连线端点「"+n
                    +"」不在本批次设备中（请给设备填 name），未修改拓扑";}}
        String originalJson=Json.projectToJson(p);
        if(clear){
            p.devices.clear();p.links.clear();p.notes.clear();
            p.shapes.clear();p.pdus.clear();resetCliSessions();}
        StringBuilder out=new StringBuilder();
        ArrayList<Device> added=new ArrayList<Device>();
        int devFail=0;
        for(Object o:(List<?>)devsObj){
            Map<String,Object> m=Json.map(o);
            int beforeCount=p.devices.size();
            String r=addDevice(m);
            out.append(r).append("\n");
            if(p.devices.size()>beforeCount)added.add(p.devices.get(p.devices.size()-1));
            else devFail++;
        }
        int linked=0,linkFail=0;
        if(linksObj instanceof List)for(Object o:(List<?>)linksObj){
            String r=addLink(Json.map(o));
            out.append(r).append("\n");
            if(r.startsWith("已连线"))linked++;else linkFail++;}
        boolean anyDown=false;
        for(Device d:added)for(Iface f:d.ifaces)
            if(f.parent.length()==0&&!f.up&&p.linkOf(d.id,f.name)!=null)anyDown=true;
        if(anyDown)out.append("提示：路由器接口默认 shutdown，连线口未开启前链路不通；"
            +"用 run_cli 逐台 interface <口> + ip address + no shutdown 配置后再 verify_all。\n");
        int wantDev=((List<?>)devsObj).size();
        int wantLink=linksObj instanceof List?((List<?>)linksObj).size():0;
        if(devFail>0||linkFail>0){
            out.append("搭建部分失败：设备 ").append(added.size()).append("/").append(wantDev)
               .append("，连线 ").append(linked).append("/").append(wantLink)
               .append("。当前拓扑：\n").append(AiCore.topologySummary(p));
            restore(originalJson);resetCliSessions();
            return "错误："+out.toString()
                +"\n已回滚：原拓扑完整恢复，未保留部分搭建结果。";}
        out.append("搭建完成：新增 ").append(added.size()).append(" 台设备、")
           .append(linked).append(" 条连线。当前拓扑：\n")
           .append(AiCore.topologySummary(p));
        return out.toString();
    }
    String autoLayout(){
        if(p.devices.isEmpty())return "错误：画布上没有设备";
        ArrayList<Device> top=new ArrayList<Device>(),mid=new ArrayList<Device>(),
            bot=new ArrayList<Device>();
        for(Device d:p.devices){
            if(d.type==DevType.ROUTER||d.type==DevType.WIRELESS||d.type==DevType.ASA||d.type==DevType.CLOUD)top.add(d);
            else if(d.type==DevType.SWITCH||d.type==DevType.HUB||d.type==DevType.AP)mid.add(d);
            else bot.add(d);}
        placeRow(top,220);placeRow(mid,470);placeRow(bot,720);
        StringBuilder b=new StringBuilder("已自动排版 "+p.devices.size()+" 台设备：\n");
        for(Device d:p.devices)b.append(d.name).append(" (").append((int)d.x)
            .append(",").append((int)d.y).append(") ");
        return b.toString().trim();
    }
    void placeRow(ArrayList<Device> row,float y){
        if(row.isEmpty())return;
        float gap=Math.max(190,840f/Math.max(1,row.size()));
        float startX=420-(row.size()-1)*gap/2;
        for(int i=0;i<row.size();i++){row.get(i).x=startX+i*gap;row.get(i).y=y;}
    }
    String screenshotTopology(){
        StringBuilder b=new StringBuilder("拓扑快照（项目「"+p.name+"」）：\n");
        if(p.devices.isEmpty())b.append("（空画布）\n");
        for(Device d:p.devices){
            b.append("- ").append(d.name).append(" [").append(AiCore.typeCn(d.type))
             .append(" ").append(d.model()).append("] 位置(").append((int)d.x)
             .append(",").append((int)d.y).append(")");
            Iface f=d.firstIpIface();
            if(f!=null)b.append(" IP=").append(f.ip);
            b.append("\n");}
        Engine e=new Engine(p);
        for(Link l:p.links){
            Device da=p.dev(l.aDev),db=p.dev(l.bDev);
            if(da==null||db==null)continue;
            b.append("连线 ").append(da.name).append(" ").append(l.aIf)
             .append(" <-> ").append(db.name).append(" ").append(l.bIf)
             .append("（").append(l.cable).append("，")
             .append(e.linkUp(l)?"通":"不通").append("）\n");}
        return b.toString().trim();
    }
    String addLink(Map<String,Object> a){
        Device da=need(AiCore.arg(a,"a")),db=need(AiCore.arg(a,"b"));
        if(da==db)return "错误：不能把设备连到自己";
        String pa=AiCore.arg(a,"a_port"),pb=AiCore.arg(a,"b_port");
        if(pa.length()>0){pa=Cli.normIface(pa);
            if(da.iface(pa)==null)return "错误："+da.name+" 没有端口 "+pa+"，可用："+portList(da);
            if(!p.ifaceFree(da.id,pa))return "错误："+da.name+" "+pa+" 已被占用，换空闲口："+freePorts(da);}
        else{pa=p.freeIface(da,false);
            if(pa==null)return "错误："+da.name+" 没有空闲端口";}
        if(pb.length()>0){pb=Cli.normIface(pb);
            if(db.iface(pb)==null)return "错误："+db.name+" 没有端口 "+pb+"，可用："+portList(db);
            if(!p.ifaceFree(db.id,pb))return "错误："+db.name+" "+pb+" 已被占用，换空闲口："+freePorts(db);}
        else{pb=p.freeIface(db,false);
            if(pb==null)return "错误："+db.name+" 没有空闲端口";}
        String cable=AiCore.arg(a,"cable").toLowerCase();
        boolean serialPorts=pa.startsWith("Serial")&&pb.startsWith("Serial");
        if(cable.length()==0||cable.equals("auto"))
            cable=serialPorts?"serial":Engine.autoCable(da,db);
        if(!cable.equals("straight")&&!cable.equals("cross")&&!cable.equals("fiber")
            &&!cable.equals("serial")&&!cable.equals("console"))
            return "错误：cable 必须是 straight/cross/fiber/serial/console";
        if(cable.equals("serial")&&!serialPorts)
            return "错误：串行线两端都必须是 Serial 口（当前 "+da.name+" "+pa
                +" <-> "+db.name+" "+pb+"），未连线。DCE 端需 clock rate。";
        if(!cable.equals("serial")&&(pa.startsWith("Serial")||pb.startsWith("Serial")))
            return "错误：Serial 口必须用 serial 线缆连接对端 Serial 口，未连线。";
        Link l=new Link(p.nextId++,da.id,pa,db.id,pb,cable);
        p.links.add(l);
        // bring router interfaces up like PT auto when cabled in lab presets?
        // No: keep honest state, report link state so model can no shutdown.
        boolean up=new Engine(p).linkUp(l);
        return "已连线 "+da.name+" "+pa+" <-> "+db.name+" "+pb+"（"+cable+"），链路"
            +(up?"已通":"未通（检查接口是否 shutdown、线缆类型是否正确）")+"。";
    }
    String portList(Device d){
        ArrayList<String> n=new ArrayList<String>();
        for(Iface f:d.ifaces)n.add(f.name);
        return AiCore.join(n,", ");
    }
    String freePorts(Device d){
        ArrayList<String> n=new ArrayList<String>();
        for(Iface f:d.ifaces)if(p.ifaceFree(d.id,f.name)&&f.parent.length()==0)n.add(f.name);
        return n.isEmpty()?"（无）":AiCore.join(n,", ");
    }
    String removeLink(Map<String,Object> a){
        Device da=need(AiCore.arg(a,"a")),db=need(AiCore.arg(a,"b"));
        Link found=null;
        for(Link l:p.links)
            if((l.aDev==da.id&&l.bDev==db.id)||(l.aDev==db.id&&l.bDev==da.id))found=l;
        if(found==null)return "错误："+da.name+" 与 "+db.name+" 之间没有连线";
        p.links.remove(found);
        return "已删除连线 "+da.name+" "+found.aIf+" <-> "+db.name+" "+found.bIf+"。";
    }
    String setPcIp(Map<String,Object> a){
        Device d=need(AiCore.arg(a,"device"));
        if(!d.isEnd())return "错误："+d.name+" 不是终端设备，路由器/交换机请用 run_cli 配接口 IP";
        String ip=AiCore.arg(a,"ip");
        if(!Ip.valid(ip))return "错误：IP「"+ip+"」不合法，未写入";
        String mask=AiCore.arg(a,"mask");
        if(mask.length()==0)mask="255.255.255.0";
        String he=Ip.hostError(ip,mask);
        if(he.length()>0)return "错误："+he+"，未写入";
        String gw=AiCore.arg(a,"gateway");
        if(gw.length()>0){
            if(!Ip.valid(gw))return "错误：网关「"+gw+"」不合法，未写入";
            if(!Ip.inSubnet(gw,ip,mask))return "错误：网关 "+gw+" 与本机 "+ip+"/"+Ip.prefixLen(mask)+" 不在同一网段，未写入";}
        String dns=AiCore.arg(a,"dns");
        if(dns.length()>0&&!Ip.valid(dns)
            &&!dns.matches("[A-Za-z0-9][A-Za-z0-9.-]*"))
            return "错误：DNS「"+dns+"」不合法，未写入";
        Iface f=d.iface("FastEthernet0");
        if(f==null)f=d.ifaces.get(0);
        f.ip=ip;f.mask=mask;f.up=true;
        d.pcMode="static";
        if(gw.length()>0)d.gateway=gw;
        if(dns.length()>0)d.dns=dns;
        return "已设置 "+d.name+" IP="+ip+"/"+Ip.prefixLen(mask)
            +(d.gateway.length()>0?" 网关="+d.gateway:"")
            +(d.dns.length()>0?" DNS="+d.dns:"")+"。";
    }

    double numArg(Map<String,Object> a,String k,double def){
        Object o=a.get(k);
        double v;
        if(o instanceof Number)v=((Number)o).doubleValue();
        else try{v=Double.parseDouble(String.valueOf(o));}catch(Exception e){return def;}
        return Double.isNaN(v)||Double.isInfinite(v)?def:v;
    }
    Boolean boolArgStrict(Map<String,Object> a,String k){
        Object o=a.get(k);if(o==null)return null;
        if(o instanceof Boolean)return (Boolean)o;
        String v=o.toString().trim().toLowerCase();
        if(v.equals("true")||v.equals("1")||v.equals("on")||v.equals("开"))return Boolean.TRUE;
        if(v.equals("false")||v.equals("0")||v.equals("off")||v.equals("关"))return Boolean.FALSE;
        return null;}
    boolean boolArg(Map<String,Object> a,String k,boolean def){
        Object o=a.get(k);
        if(o instanceof Boolean)return (Boolean)o;
        if(o==null)return def;
        String s=o.toString().trim().toLowerCase();
        if(s.equals("true")||s.equals("1")||s.equals("on")||s.equals("开"))return true;
        if(s.equals("false")||s.equals("0")||s.equals("off")||s.equals("关"))return false;
        return def;
    }
    String setInterface(Map<String,Object> a){
        Device d=need(AiCore.arg(a,"device"));
        String port=Cli.normIface(AiCore.arg(a,"port"));
        Iface f=d.iface(port);
        if(f==null)return "错误："+d.name+" 没有接口 "+port+"，可用："+portList(d);
        String ip=AiCore.arg(a,"ip"),mask=AiCore.arg(a,"mask");
        if(ip.length()>0){
            if(!Ip.valid(ip))return "错误：IP「"+ip+"」不合法";
            String m2=mask.length()>0?mask:"255.255.255.0";
            String he=Ip.hostError(ip,m2);
            if(he.length()>0)return "错误："+he+"，未写入";
            f.ip=ip;f.mask=m2;
        }
        if(a.containsKey("up"))f.up=boolArg(a,"up",f.up);
        return "已设置 "+d.name+" "+f.name+(f.hasIp()?" "+f.ip+"/"+Ip.prefixLen(f.mask):"")
            +" "+new Engine(p).ifaceState(d,f).text()+"。";
    }
    String serverService(Map<String,Object> a){
        Device d=need(AiCore.arg(a,"device"));
        if(d.type!=DevType.SERVER)return "错误："+d.name+" 不是服务器";
        String svc=AiCore.arg(a,"service").toLowerCase();
        Boolean onB=a.containsKey("on")?boolArgStrict(a,"on"):Boolean.TRUE;
        if(onB==null)return "错误：on 必须是 true/false，收到「"+AiCore.arg(a,"on")+"」，未修改";
        boolean on=onB;
        String val=AiCore.arg(a,"value");
        if(svc.equals("web")){d.httpOn=on;if(val.length()>0)d.httpText=val;}
        else if(svc.equals("dns")){d.dnsOn=on;
            if(val.contains("=")){String[] kv=val.split("=",2);
                d.dnsRecords.put(kv[0].trim(),kv[1].trim());}}
        else if(svc.equals("dhcp")){d.dhcpServerOn=on;
            if(val.length()>0){
                String err=parseDhcpValue(d,val);
                if(err!=null)return err;}}
        else if(svc.equals("mail")){d.mailOn=on;if(val.length()>0)d.mailDomain=val;}
        else if(svc.equals("ftp"))d.ftpOn=on;
        else if(svc.equals("tftp"))d.tftpOn=on;
        else if(svc.equals("aaa"))d.aaaOn=on;
        else return "错误：service 必须是 web/dns/dhcp/mail/ftp/tftp/aaa";
        return "已"+(on?"开启":"关闭")+" "+d.name+" 的 "+svc+" 服务"
            +(val.length()>0?"（"+val+"）":"")+"。";
    }
    // DHCP pool value forms: "192.168.1.100-192.168.1.200",
    // "192.168.1.100 192.168.1.200 [gateway] [dns] [mask]",
    // "pool=192.168.1.100-200 gw=192.168.1.1 dns=8.8.8.8 mask=255.255.255.0"
    String parseDhcpValue(Device d,String val){
        String v=val.trim();
        for(String tok:v.split("[,\\s]+")){
            if(tok.startsWith("gw=")||tok.startsWith("gateway="))
                d.dhcpGateway=tok.substring(tok.indexOf('=')+1);
            else if(tok.startsWith("dns="))d.dhcpDns=tok.substring(4);
            else if(tok.startsWith("mask="))d.dhcpMask=tok.substring(5);
            else if(tok.startsWith("pool="))v=tok.substring(5);}
        java.util.regex.Matcher m=java.util.regex.Pattern
            .compile("(\\d+\\.\\d+\\.\\d+\\.\\d+)\\s*-\\s*(\\d{1,3})(?![\\d.])").matcher(v);
        if(m.find()&&Ip.valid(m.group(1))){
            String start=m.group(1);
            String end=start.substring(0,start.lastIndexOf('.')+1)+m.group(2);
            v=start+"-"+end;}
        String[] ips=v.replaceAll("[^0-9.\\- ]"," ").trim().split("[\\-\\s]+");
        ArrayList<String> good=new ArrayList<String>();
        for(String ip:ips)if(Ip.valid(ip))good.add(ip);
        if(good.isEmpty())return "错误：DHCP 地址池格式应为 起始IP-结束IP，如 192.168.1.100-192.168.1.200";
        d.dhcpStart=good.get(0);
        if(good.size()>=2){
            String end=good.get(1);
            // short end form 192.168.1.100-200
            d.dhcpEnd=end;
        }else{
            long a=Ip.parse(d.dhcpStart);
            long end=Math.min((a&0xFFFFFF00L)|254,a+50);
            d.dhcpEnd=Ip.fmt(end);}
        if(Ip.parse(d.dhcpEnd)<Ip.parse(d.dhcpStart))
            return "错误：DHCP 地址池结束 IP 小于起始 IP";
        if(d.dhcpMask.length()==0||!Ip.valid(d.dhcpMask))d.dhcpMask="255.255.255.0";
        return null;}
    // ---- v2.8 MCP gap tools ----
    String snapshotCreate(Map<String,Object> a){
        String name=AiCore.arg(a,"name");
        if(name.length()==0)name="snap"+(SNAPSHOTS.size()+1);
        LAST_RESTORE=name;
        SNAPSHOTS.put(name,new String[]{Json.projectToJson(p),
            new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss")
                .format(new java.util.Date())});
        return "\u0001"+envelope(true,
            "{\"applied\":true,\"name\":"+Json.q(name)
            +",\"devices\":"+p.devices.size()+",\"links\":"+p.links.size()+"}",
            "已创建快照「"+name+"」（"+p.devices.size()+" 台设备，"
            +p.links.size()+" 条连线）。改配置前先 snapshot、改后 verify，"
            +"出问题用 snapshot_restore 回滚。",null,"");}
    String snapshotList(){
        StringBuilder data=new StringBuilder("{\"snapshots\":[");
        StringBuilder msg=new StringBuilder("快照列表：\n");
        boolean first=true;
        for(Map.Entry<String,String[]> e:SNAPSHOTS.entrySet()){
            if(!first)data.append(",");first=false;
            data.append("{\"name\":").append(Json.q(e.getKey()))
                .append(",\"time\":").append(Json.q(e.getValue()[1])).append("}");
            msg.append("- ").append(e.getKey()).append("（")
               .append(e.getValue()[1]).append("）\n");}
        data.append("]}");
        if(SNAPSHOTS.isEmpty())msg.append("（暂无快照，先 snapshot_create）");
        return "\u0001"+envelope(true,data.toString(),msg.toString().trim(),null,"");}
    String snapshotRestore(Map<String,Object> a){
        String name=AiCore.arg(a,"name");
        String[] snap=SNAPSHOTS.get(name);
        if(snap==null)return "错误：找不到快照「"+name+"」，先 snapshot_list 查看";
        restore(snap[0]);LAST_RESTORE=name;resetCliSessions();
        return "\u0001"+envelope(true,"{\"applied\":true,\"name\":"+Json.q(name)+",\"baseline\":"+Json.q(name)+"}",
            "已恢复快照「"+name+"」（get_config_diff 默认基线为最近恢复/创建的快照「"+name+"」）。当前拓扑：\n"+AiCore.topologySummary(p),null,"");}
    String configDiff(Map<String,Object> a){
        String name=AiCore.arg(a,"snapshot");
        String baseJson;
        if(name.length()>0){
            String[] snap=SNAPSHOTS.get(name);
            if(snap==null)return "错误：找不到快照「"+name+"」";
            baseJson=snap[0];
        }else if(LAST_RESTORE.length()>0&&SNAPSHOTS.containsKey(LAST_RESTORE)){
            name=LAST_RESTORE;baseJson=SNAPSHOTS.get(name)[0];
        }else if(!SNAPSHOTS.isEmpty()){
            for(String k:SNAPSHOTS.keySet())name=k;
            baseJson=SNAPSHOTS.get(name)[0];
        }else if(!UNDO.isEmpty()){name="上一步操作前";baseJson=UNDO.get(UNDO.size()-1);}
        else return "错误：没有可对比的基线，先 snapshot_create 再改配置";
        Project base=Json.projectFromJson(baseJson);
        StringBuilder msg=new StringBuilder("配置差异（基线快照「"+name+"」 -> 当前）：\n");
        int added=0,removed=0;
        LinkedHashSet<String> names=new LinkedHashSet<String>();
        for(Device d:base.devices)names.add(d.name);
        for(Device d:p.devices)names.add(d.name);
        for(String dn:names){
            Device bd=base.devByName(dn),cd=p.devByName(dn);
            if(bd==null){msg.append("+ 新增设备 ").append(dn).append("\n");added++;continue;}
            if(cd==null){msg.append("- 删除设备 ").append(dn).append("\n");removed++;continue;}
            LinkedHashSet<String> bl=diffLines(AiCore.deviceConfig(base,bd));
            LinkedHashSet<String> cl=diffLines(AiCore.deviceConfig(p,cd));
            // QC13: PC runtime routes explicitly in diff scope
            for(RouteCfg r:bd.isEnd()?bd.staticRoutes:new ArrayList<RouteCfg>())bl.add("PC路由 "+r.net+" "+r.mask+" via "+r.nextHop);
            for(RouteCfg r:cd.isEnd()?cd.staticRoutes:new ArrayList<RouteCfg>())cl.add("PC路由 "+r.net+" "+r.mask+" via "+r.nextHop);
            for(String l:cl)if(!bl.contains(l)){msg.append("+ ").append(dn)
                .append(": ").append(l.trim()).append("\n");added++;}
            for(String l:bl)if(!cl.contains(l)){msg.append("- ").append(dn)
                .append(": ").append(l.trim()).append("\n");removed++;}}
        if(added==0&&removed==0)msg.append("（无差异）");
        return "\u0001"+envelope(true,
            "{\"added\":"+added+",\"removed\":"+removed+",\"baseline\":"+Json.q(name)+"}",
            msg.toString().trim(),null,"");}
    static LinkedHashSet<String> diffLines(String cfg){
        LinkedHashSet<String> out=new LinkedHashSet<String>();
        for(String l:cfg.split("\n")){String t=l.trim();
            if(t.startsWith("C ")||t.startsWith("S ")
                ||t.equals("[直连 connected]")||t.equals("[静态 static]"))continue;
            out.add(l);}
        return out;}
    String verifyRouting(Map<String,Object> a){
        Engine e=new Engine(p);
        if(p.devices.isEmpty())return "\u0001"+envelope(false,"{\"problems\":1}",
            "路由验证：\n✗ 画布为空（0 台设备），无可验证的路由",null,"EMPTY");
        ArrayList<String> problems=new ArrayList<String>();
        StringBuilder msg=new StringBuilder("路由验证：\n");
        String src=AiCore.arg(a,"src"),dst=AiCore.arg(a,"dst");
        if(src.length()>0&&dst.length()>0){
            Device s=need(src);String ip=resolveDstIp(dst);
            SimResult r=e.ping(s,ip);
            msg.append(src).append(" -> ").append(dst).append("：")
               .append(r.ok?"通":"不通").append("\n");
            if(!r.hops.isEmpty())msg.append("路径：")
                .append(Labs.joinHops(r.hops)).append("\n");
            if(!r.ok)problems.add(r.reason);
        }
        int routerCount=0,routeTotal=0,upIpIfaces=0;
        for(Device d:p.devices){
            if(d.canRoute()){routerCount++;
                routeTotal+=e.routes(d).size();
                for(Iface f:d.ifaces)if(f.hasIp()&&e.ifaceUpEff(d,f))upIpIfaces++;
                boolean anyUp=false;
                for(Iface f:d.ifaces)if(f.hasIp()&&e.ifaceUpEff(d,f))anyUp=true;
                if(!anyUp)problems.add(d.name+" 没有已开启、已连线且配了 IP 的接口（接口全 down/未连线/未配 IP），路由表为空，不能算路由正常");
                // QC2: configured+linked but shutdown => routes vanished
                for(Iface f:d.ifaces)
                    if(f.hasIp()&&!f.up&&p.linkOf(d.id,
                            f.parent.length()>0?f.parent:f.name)!=null)
                        problems.add(d.name+" 接口 "+f.name+" 已配 IP "+f.ip
                            +" 且已连线但处于 shutdown，其直连/静态路由已消失（no shutdown 恢复）");}
            if(!d.isRouterLike()&&d.type!=DevType.SWITCH)continue;
            for(RouteCfg rc:d.staticRoutes){
                if(rc.nextHop.length()==0&&rc.iface.length()==0)
                    problems.add(d.name+" 静态路由 "+rc.net+"/"+Ip.prefixLen(rc.mask)+" 既无下一跳也无出口接口，未装表");
                if(rc.iface.length()>0){
                    Iface xf=d.iface(rc.iface);
                    if(xf==null)problems.add(d.name+" 静态路由 "+rc.net+"/"+Ip.prefixLen(rc.mask)+" 出口接口 "+rc.iface+" 不存在，未装表");
                    else if(!xf.up)problems.add(d.name+" 静态路由 "+rc.net+"/"+Ip.prefixLen(rc.mask)+" 出口接口 "+rc.iface+" 未开启（shutdown），未装表");
                    else if(rc.nextHop.length()==0&&!rc.iface.startsWith("Serial")
                            &&!(xf.hasIp()&&Ip.inSubnet(rc.net,xf.ip,xf.mask)))
                        problems.add(d.name+" 静态路由 "+rc.net+"/"+Ip.prefixLen(rc.mask)+" 为以太网出口型（无下一跳）且目标网段不在出口接口网段内，会 ARP 目标地址无人应答，应改下一跳型或接口+下一跳型");
                    // exit-only toward its own connected subnet is valid
                    // (point-to-point Ethernet): not a problem (D6)
                }
                if(rc.nextHop.length()>0&&e.connectedIfaceFor(d,rc.nextHop)==null){
                    problems.add(d.name+" 静态路由 "+rc.net+"/"+Ip.prefixLen(rc.mask)
                        +" 下一跳 "+rc.nextHop+" 非直连/不可达，未装表");
                    continue;}
                Device owner=rc.nextHop.length()>0?e.deviceByIp(rc.nextHop):null;
                if(rc.nextHop.length()>0&&owner==null)
                    problems.add(d.name+" 静态路由 "+rc.net+"/"+Ip.prefixLen(rc.mask)
                        +" 下一跳 "+rc.nextHop+" 不存在（直连网段内没有设备配置该地址），报文到此无下一跳");
                if(owner!=null&&owner.isEnd())
                    problems.add(d.name+" 静态路由下一跳 "+rc.nextHop
                        +" 是终端 "+owner.name+"，不能转发");}
            if(d.ospfOn){
                Cli cli=new Cli(p,d);
                String nb=cli.showOspf(new String[]{"show","ip","ospf","neighbor"});
                if(nb.contains("无 OSPF 邻居"))
                    problems.add(d.name+" OSPF 已启用但无邻居（检查 network/区域/链路）");}
            if(d.ripOn&&d.ripNets.isEmpty())
                problems.add(d.name+" RIP 已启用但没有 network 宣告");
            if(d.eigrpOn&&d.eigrpNets.isEmpty())
                problems.add(d.name+" EIGRP 已启用但没有 network 宣告");}
        // QC1/QC3: default end-to-end evaluation; missing routes
        // must not false-green. Cross-subnet terminal pairs + lab goals.
        if(src.length()==0||dst.length()==0){
            ArrayList<Device> ends=new ArrayList<Device>();
            for(Device d:p.devices)if(d.isEnd()&&d.firstIpIface()!=null)ends.add(d);
            for(Device s2:ends)for(Device t2:ends){
                if(s2==t2)continue;
                Iface sf=s2.firstIpIface(),tf=t2.firstIpIface();
                if(Ip.inSubnet(tf.ip,sf.ip,sf.mask))continue;
                SimResult r=e.ping(s2,tf.ip);
                if(!r.ok)problems.add("端到端 "+s2.name+" -> "+t2.name
                    +"（"+tf.ip+"）不通："+r.reason);}
            if(curLabTitle.length()>0)for(Lab lab:Labs.allLabs())
                if((lab.title.equals(curLabTitle)||lab.id.equals(curLabTitle))
                        &&Labs.isLabProject(lab,p)){
                    for(String[] row:Labs.checkResults(lab,p))
                        if(!row[1].equals("1"))
                            problems.add("实验目标未达成："+row[0]+"（"+row[2]+"）");
                    break;}}
        boolean crossSubnet=false;
        {ArrayList<Device> ends2=new ArrayList<Device>();
         for(Device d:p.devices)if(d.isEnd()&&d.firstIpIface()!=null)ends2.add(d);
         for(Device s2:ends2)for(Device t2:ends2)if(s2!=t2
             &&!Ip.inSubnet(t2.firstIpIface().ip,s2.firstIpIface().ip,s2.firstIpIface().mask))
             crossSubnet=true;}
        if(routerCount==0&&!crossSubnet)
            msg.append("ℹ 路由验证不适用：拓扑里没有路由器/三层设备，且终端同网段无需路由（本项不计失败）\n");
        else if(routerCount==0)problems.add("终端跨网段但拓扑里没有路由器/三层设备，跨网段无路可走");
        else if(routeTotal==0)problems.add("所有路由器路由表均为空（无直连/静态/动态路由），不能算路由正常");
        for(String pr:problems)msg.append("✗ ").append(pr).append("\n");
        if(problems.isEmpty())msg.append("✓ 未发现路由问题（路由表共 "+routeTotal+" 条）\n");
        return "\u0001"+envelope(problems.isEmpty(),
            "{\"problems\":"+problems.size()+"}",msg.toString().trim(),
            null,problems.isEmpty()?"":"ROUTING_PROBLEM");}
    String verifyVlan(){
        Engine e=new Engine(p);
        if(p.devices.isEmpty())return "\u0001"+envelope(false,
            "{\"problems\":1,\"status\":\"fail\"}",
            "VLAN 验证：\n✗ 画布为空（0 台设备）",null,"EMPTY");
        ArrayList<Device> switches=new ArrayList<Device>();
        for(Device d:p.devices)if(d.type==DevType.SWITCH)switches.add(d);
        if(switches.isEmpty())return "\u0001"+envelope(false,
            "{\"problems\":0,\"warnings\":0,\"info\":1,\"status\":\"not_applicable\",\"checked\":false}",
            "VLAN 验证：\nℹ 不适用：拓扑中没有交换机，VLAN 隔离未验证（未验证不算通过）",
            null,"NOT_APPLICABLE");
        ArrayList<String> problems=new ArrayList<String>();
        ArrayList<String> vwarnings=new ArrayList<String>();
        ArrayList<String> vinfo=new ArrayList<String>();
        StringBuilder msg=new StringBuilder("VLAN 验证：\n");
        for(Device d:switches){
            msg.append(d.name).append(" VLAN ").append(d.vlans.keySet()).append("\n");
            for(Iface f:d.ifaces){
                if(f.name.startsWith("Vlan")){
                    int v=Engine.parseVlanNum(f.name);
                    if(f.hasIp()){
                        if(!e.vlanExists(d,v))
                            problems.add(d.name+" "+f.name+" 的 VLAN "+v
                                +" 不存在，SVI inactive 不转发");
                        else if(!f.up)
                            problems.add(d.name+" "+f.name
                                +" SVI 已配 IP 但 shutdown，网关不可达");
                        else if(!e.sviActive(d,f))
                            problems.add(d.name+" "+f.name
                                +" SVI down/down：VLAN "+v
                                +" 没有活动成员端口，网关不可达");}
                    continue;}
                if(f.routed)continue;
                Engine.IfaceState st=e.ifaceState(d,f);
                Link link=p.linkOf(d.id,f.name);
                if(st.mode.equals("access")&&st.inactive
                        &&(link!=null||"access".equals(f.swMode)
                            ||f.accessVlan!=1))
                    problems.add(d.name+" "+f.name+" access VLAN "
                        +f.accessVlan+" 不存在，端口 inactive 不转发");
                if(st.mode.equals("trunk")){
                    if(!e.vlanExists(d,f.nativeVlan))
                        problems.add(d.name+" "+f.name+" trunk native VLAN "
                            +f.nativeVlan+" 不存在，端口 inactive");
                    for(Integer v:f.trunkAllowed)
                        if(v>0&&!e.vlanExists(d,v))
                            problems.add(d.name+" "+f.name
                                +" trunk allowed VLAN "+v+" 在本机不存在");
                    if(link!=null){
                        int oid=link.aDev==d.id?link.bDev:link.aDev;
                        String oif=link.aDev==d.id?link.bIf:link.aIf;
                        Device peer=p.dev(oid);
                        Iface pf=peer==null?null:peer.iface(oif);
                        if(peer!=null&&pf!=null){
                            if(!e.linkUp(link))
                                problems.add(d.name+" "+f.name
                                    +" trunk 链路 down："+e.linkDownReason(link));
                            else if(peer.type==DevType.SWITCH&&!pf.routed){
                                Engine.IfaceState pst=e.ifaceState(peer,pf);
                                if(!pst.mode.equals("trunk"))
                                    problems.add(d.name+" "+f.name
                                        +" 是 trunk，但对端 "+peer.name+" "
                                        +pf.name+" 是 "+pst.mode
                                        +"，两端模式不一致");
                                else{
                                    if(f.nativeVlan!=pf.nativeVlan)
                                        problems.add(d.name+" "+f.name
                                            +" 与 "+peer.name+" "+pf.name
                                            +" trunk native VLAN 不一致（"
                                            +f.nativeVlan+" vs "+pf.nativeVlan+"）");
                                    boolean any=false;
                                    for(Integer v:d.vlans.keySet())
                                        if((f.trunkAllowed.isEmpty()
                                                ||f.trunkAllowed.contains(v))
                                            &&(pf.trunkAllowed.isEmpty()
                                                ||pf.trunkAllowed.contains(v)))
                                            any=true;
                                    if(!any)problems.add(d.name+" "+f.name
                                        +" 与 "+peer.name+" "+pf.name
                                        +" trunk allowed 无共同 VLAN（"
                                        +st.trunkAllowed+" vs "
                                        +pst.trunkAllowed+"），无 VLAN 能通过");
                                    // used VLANs excluded by allowed
                                    LinkedHashSet<Integer> used=
                                        new LinkedHashSet<Integer>();
                                    for(Device sw:new Device[]{d,peer})
                                        for(Iface mf:sw.ifaces){
                                            if(mf.name.startsWith("Vlan")
                                                    &&mf.hasIp())
                                                used.add(Engine.parseVlanNum(mf.name));
                                            else if(!mf.routed
                                                    &&!"trunk".equals(mf.swMode)
                                                    &&p.linkOf(sw.id,mf.name)!=null)
                                                used.add(mf.accessVlan);}
                                    for(Integer v:used)
                                        if(e.vlanExists(d,v)
                                            &&(!(f.trunkAllowed.isEmpty()
                                                    ||f.trunkAllowed.contains(v))
                                                ||!(pf.trunkAllowed.isEmpty()
                                                    ||pf.trunkAllowed.contains(v))))
                                            problems.add("VLAN "+v
                                                +" 已被成员口/SVI 使用，但 trunk "
                                                +d.name+" "+f.name+" <-> "
                                                +peer.name+" "+pf.name
                                                +" allowed 排除了它，跨交换机不通");}}
                            else if(peer.isRouterLike()){
                                LinkedHashSet<Integer> subs=
                                    new LinkedHashSet<Integer>();
                                for(Iface sf:peer.ifaces)
                                    if(sf.parent.equalsIgnoreCase(pf.name)
                                            &&sf.dot1q>0)subs.add(sf.dot1q);
                                for(Integer v:subs)
                                    if(!(f.trunkAllowed.isEmpty()
                                            ||f.trunkAllowed.contains(v)))
                                        problems.add(d.name+" "+f.name
                                            +" trunk allowed "+st.trunkAllowed
                                            +" 排除了路由器子接口 VLAN "+v
                                            +"，单臂路由该 VLAN 不通");
                                if(subs.isEmpty()&&pf.dot1q==0
                                        &&f.nativeVlan!=1)
                                    vinfo.add(d.name+" "+f.name
                                        +" trunk native="+f.nativeVlan
                                        +" 接路由器物理口，未打标流量进入 native VLAN，请确认与网关规划一致");}}}}}}
        // Gateway VLAN + reachability (direct switch or via hub chain)
        for(Device pc:p.devices){
            if(!pc.isEnd()||pc.gateway.length()==0)continue;
            Iface pf=pc.firstIpIface();if(pf==null)continue;
            int pcVlan=-1;Device attachSw=null;
            ArrayDeque<Device> qq=new ArrayDeque<Device>();
            HashSet<Integer> seenDev=new HashSet<Integer>();
            qq.add(pc);seenDev.add(pc.id);
            while(!qq.isEmpty()&&pcVlan<0){
                Device cur=qq.poll();
                for(Link l:p.links){
                    int oid=l.aDev==cur.id?l.bDev:(l.bDev==cur.id?l.aDev:-1);
                    if(oid<0||seenDev.contains(oid))continue;
                    String oif=l.aDev==cur.id?l.bIf:l.aIf;
                    Device other=p.dev(oid);if(other==null)continue;
                    Iface of=other.iface(oif);if(of==null)continue;
                    if(other.type==DevType.SWITCH&&!of.routed){
                        Engine.IfaceState ost=e.ifaceState(other,of);
                        pcVlan=ost.vlan;attachSw=other;break;}
                    if(other.type==DevType.HUB){
                        seenDev.add(oid);qq.add(other);}}}
            if(pcVlan<0)continue;
            Device gwOwner=e.deviceByIp(pc.gateway);
            if(gwOwner==null){
                problems.add(pc.name+" 网关 "+pc.gateway
                    +" 不存在（没有设备配置该地址），跨网段不通");
                continue;}
            for(Iface gf:gwOwner.ifaces){
                if(!gf.hasIp()||!gf.ip.equals(pc.gateway))continue;
                int gwVlan=-1;
                if(gf.name.startsWith("Vlan"))gwVlan=Engine.parseVlanNum(gf.name);
                else if(gf.dot1q>0)gwVlan=gf.dot1q;
                else{
                    Link gl=p.linkOf(gwOwner.id,
                        gf.parent.length()>0?gf.parent:gf.name);
                    if(gl!=null){
                        int oid=gl.aDev==gwOwner.id?gl.bDev:gl.aDev;
                        String oif=gl.aDev==gwOwner.id?gl.bIf:gl.aIf;
                        Device gsw=p.dev(oid);
                        Iface gsp=gsw==null?null:gsw.iface(oif);
                        if(gsw!=null&&gsw.type==DevType.SWITCH&&gsp!=null)
                            gwVlan=e.ifaceState(gsw,gsp).vlan;}}
                if(gwVlan>0&&gwVlan!=pcVlan)
                    problems.add(pc.name+" 在 VLAN "+pcVlan+"，但网关 "
                        +pc.gateway+" 在 "+gwOwner.name+" "+gf.name
                        +"（VLAN "+gwVlan+"），网关归属错配，PC 到不了网关");
                else if(!e.ifaceUpEff(gwOwner,gf)){
                    Engine.IfaceState gst=e.ifaceState(gwOwner,gf);
                    problems.add(pc.name+" 网关 "+pc.gateway+" 在 "
                        +gwOwner.name+" "+gf.name+" "+gst.text()
                        +"，PC 到不了网关");}
                else{
                    String[] fr=new String[1];
                    if(e.l2Reach(pc,pf,pc.gateway,fr)==null)
                        problems.add(pc.name+" 到不了网关 "+pc.gateway
                            +"："+fr[0]);}}}
        // L2 domains per (switch,VLAN), joined only by valid trunks.
        HashMap<String,String> parent=new HashMap<String,String>();
        java.util.function.Function<String,String> find=new java.util.function.Function<String,String>(){
            public String apply(String x){
                String r=parent.get(x);
                if(r==null){parent.put(x,x);return x;}
                if(r.equals(x))return x;
                String root=apply(r);parent.put(x,root);return root;}};
        for(Device d:switches)for(Integer v:d.vlans.keySet())
            find.apply(d.id+":"+v);
        for(Link l:p.links){
            Device a=p.dev(l.aDev),b=p.dev(l.bDev);
            if(a==null||b==null||a.type!=DevType.SWITCH
                ||b.type!=DevType.SWITCH||!e.linkUp(l))continue;
            Iface fa=a.iface(l.aIf),fb=b.iface(l.bIf);
            if(fa==null||fb==null||!"trunk".equals(fa.swMode)
                ||!"trunk".equals(fb.swMode))continue;
            if(fa.nativeVlan!=fb.nativeVlan)continue;
            for(Integer v:a.vlans.keySet()){
                if(!b.vlans.containsKey(v))continue;
                if(!(fa.trunkAllowed.isEmpty()||fa.trunkAllowed.contains(v)))
                    continue;
                if(!(fb.trunkAllowed.isEmpty()||fb.trunkAllowed.contains(v)))
                    continue;
                String ra=find.apply(a.id+":"+v),rb=find.apply(b.id+":"+v);
                if(!ra.equals(rb))parent.put(ra,rb);}}
        HashMap<String,Integer> memberCount=new HashMap<String,Integer>();
        HashSet<String> sviDomains=new HashSet<String>();
        HashSet<String> trunkDomains=new HashSet<String>();
        for(Device d:switches)for(Iface f:d.ifaces){
            if(f.name.startsWith("Vlan")&&f.hasIp()&&e.sviActive(d,f))
                sviDomains.add(find.apply(d.id+":"+Engine.parseVlanNum(f.name)));
            if(f.routed||f.name.startsWith("Vlan"))continue;
            Link l=p.linkOf(d.id,f.name);if(l==null||!e.linkUp(l))continue;
            if("trunk".equals(f.swMode)){
                int oid=l.aDev==d.id?l.bDev:l.aDev;
                Device peer=p.dev(oid);
                if(peer!=null&&(peer.type==DevType.SWITCH||peer.isRouterLike()))
                    for(Integer v:d.vlans.keySet())
                        if(f.trunkAllowed.isEmpty()||f.trunkAllowed.contains(v))
                            trunkDomains.add(find.apply(d.id+":"+v));}
            else{
                String key=find.apply(d.id+":"+f.accessVlan);
                memberCount.put(key,memberCount.containsKey(key)
                    ?memberCount.get(key)+1:1);}}
        for(Device d:switches)for(Iface f:d.ifaces){
            if(f.routed||f.name.startsWith("Vlan")
                ||"trunk".equals(f.swMode))continue;
            Link l=p.linkOf(d.id,f.name);if(l==null||!e.linkUp(l))continue;
            int v=f.accessVlan;String key=find.apply(d.id+":"+v);
            Integer cnt=memberCount.get(key);
            if(cnt==null||cnt.intValue()!=1)continue;
            if(sviDomains.contains(key)||trunkDomains.contains(key))continue;
            Device peer=p.dev(l.aDev==d.id?l.bDev:l.aDev);
            Iface pf=peer!=null?peer.firstIpIface():null;
            if(pf==null)continue;
            boolean conflict=false;String conflictWhy="";
            for(Device d2:switches)for(Iface f2:d2.ifaces){
                if(f2.routed||f2.name.startsWith("Vlan")
                    ||"trunk".equals(f2.swMode))continue;
                Link l2=p.linkOf(d2.id,f2.name);
                if(l2==null||!e.linkUp(l2))continue;
                String key2=find.apply(d2.id+":"+f2.accessVlan);
                if(key2.equals(key))continue;
                Device peer2=p.dev(l2.aDev==d2.id?l2.bDev:l2.aDev);
                Iface pf2=peer2!=null?peer2.firstIpIface():null;
                if(pf2!=null&&Ip.inSubnet(pf2.ip,pf.ip,pf.mask)){
                    conflict=true;
                    conflictWhy=f2.accessVlan==v
                        ?"同为 VLAN "+v+" 但两台交换机之间没有有效 trunk 连通域"
                        :"同网段对端在 VLAN "+f2.accessVlan;}}
            if(conflict)problems.add(d.name+" 接口 "+f.name+" 在 VLAN "+v
                +"，但该连通域只有这一个成员口（无 SVI、无有效 trunk 承载），"
                +conflictWhy+"，"+peer.name+" 被隔离，ping 不通");}
        boolean anyDivision=false;
        for(Device d:switches){
            int connAccess=0;boolean allDefault=true,hasTrunk=false;
            for(Iface f:d.ifaces){
                if("trunk".equals(f.swMode))hasTrunk=true;
                if(f.routed||f.name.startsWith("Vlan"))continue;
                if(p.linkOf(d.id,f.name)!=null){connAccess++;
                    if("trunk".equals(f.swMode)||f.accessVlan!=1)
                        allDefault=false;}}
            if(d.vlans.size()>1||!allDefault)anyDivision=true;
            if(connAccess>0&&allDefault&&d.vlans.size()<=1)
                vinfo.add(d.name+" 已连线的 "+connAccess
                    +" 个 access 口全在默认 VLAN 1（尚未划分 VLAN；若实验要求隔离需配 access vlan/trunk）");
            if(d.vlans.size()>1&&!hasTrunk)
                vinfo.add(d.name+" 已建多个 VLAN 且无 trunk：单机本地隔离/SVI 场景不需要 trunk；跨交换机或单臂路由时才需 trunk 上行");}
        for(String pr:problems)msg.append("✗ ").append(pr).append("\n");
        for(String w:vwarnings)msg.append("⚠ ").append(w).append("\n");
        for(String w:vinfo)msg.append("ℹ ").append(w).append("\n");
        String status;
        boolean vok;
        if(!problems.isEmpty()){status="fail";vok=false;
            msg.append("✗ VLAN 验证未通过：").append(problems.size())
               .append(" 处问题\n");}
        else if(!vwarnings.isEmpty()){status="fail";vok=false;
            msg.append("⚠ 有 ").append(vwarnings.size())
               .append(" 条 VLAN 警告（未通过：警告不算通过）\n");}
        else if(!anyDivision){status="not_verified";vok=false;
            msg.append("ℹ 未划分 VLAN，本项未验证隔离（不报“未发现问题”；连通性由 ping_matrix 判定）\n");}
        else{status="pass";vok=true;msg.append("✓ 未发现 VLAN 问题\n");}
        return "\u0001"+envelope(vok,
            "{\"problems\":"+problems.size()+",\"warnings\":"+vwarnings.size()
            +",\"info\":"+vinfo.size()+",\"status\":"+Json.q(status)+"}",
            msg.toString().trim(),vwarnings,
            vok?"":(problems.isEmpty()?"VLAN_WARNING":"VLAN_PROBLEM"));}
    int endAccessVlan(Device pc){
        ArrayDeque<Device> qq=new ArrayDeque<Device>();
        HashSet<Integer> seen=new HashSet<Integer>();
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
    String pingMatrix(){
        Engine e=new Engine(p);
        ArrayList<Device> ends=new ArrayList<Device>();
        ArrayList<Device> noIp=new ArrayList<Device>();
        for(Device d:p.devices)if(d.isEnd()){
            if(d.firstIpIface()!=null)ends.add(d);else noIp.add(d);}
        StringBuilder msg=new StringBuilder("Ping 矩阵（终端互 ping）：\n");
        int ok=0,total=0,isolated=0;
        StringBuilder cells=new StringBuilder("[");
        boolean first=true;
        for(Device d:noIp){total++;
            msg.append(d.name).append("：✗ 未配置 IP，未验证连通性\n");
            if(!first)cells.append(",");first=false;
            cells.append("{\"src\":").append(Json.q(d.name))
                 .append(",\"dst\":\"\",\"ok\":false,\"reason\":\"no-ip\"}");}
        for(Device s:ends)for(Device t:ends){
            if(s==t)continue;
            total++;
            SimResult r=e.ping(s,t.firstIpIface().ip);
            int sv=endAccessVlan(s),tv=endAccessVlan(t);
            boolean expectIso=!r.ok&&sv>0&&tv>0&&sv!=tv;
            if(r.ok)ok++;
            else if(expectIso){ok++;isolated++;}
            msg.append(s.name).append(" -> ").append(t.name).append("：")
               .append(r.ok?"通":expectIso?"不通（VLAN "+sv+"/"+tv+" 预期隔离）":"不通");
            if(!r.ok&&!expectIso)msg.append("（").append(r.reason).append("）");
            msg.append("\n");
            if(!first)cells.append(",");first=false;
            cells.append("{\"src\":").append(Json.q(s.name))
                 .append(",\"dst\":").append(Json.q(t.name))
                 .append(",\"ok\":").append(r.ok)
                 .append(",\"expected_isolation\":").append(expectIso).append("}");}
        cells.append("]");
        String status;
        if(total==0){status="not_verified";
            msg.append("✗ 没有可互 ping 的终端对（少于 2 台已配 IP 终端），连通性未验证");}
        else{status=ok==total?"pass":"fail";
            msg.append("连通/预期隔离 ").append(ok).append("/").append(total)
               .append(isolated>0?"（含预期隔离 "+isolated+" 对）":"");}
        boolean vok=status.equals("pass");
        return "\u0001"+envelope(vok,
            "{\"ok_count\":"+ok+",\"total\":"+total
            +",\"isolated\":"+isolated+",\"status\":"+Json.q(status)
            +",\"cells\":"+cells+"}",
            msg.toString().trim(),null,vok?"":"PING_MATRIX_FAIL");}
    String verifyAll(Map<String,Object> a){
        if(p.devices.isEmpty())return "\u0001"+envelope(false,
            "{\"all_ok\":false,\"devices\":0}",
            "全面验证：未通过\n✗ 画布为空（0 台设备），空拓扑不能算验证通过，先搭建拓扑再 verify_all",
            null,"EMPTY");
        String r1=verifyRouting(a),r2=verifyVlan(),r3=pingMatrix();
        // not_applicable / not_verified items are reported but do
        // not fail the aggregate (and never count as passed either).
        boolean ok=topOk(r1)
            &&(topOk(r2)||r2.contains("\"status\":\"not_applicable\"")
                ||r2.contains("\"status\":\"not_verified\""))
            &&topOk(r3); // ping 未验证（无终端对）不算全面通过
        String msg="全面验证："+(ok?"通过（不适用/未验证项已标注，不计通过）":"发现问题，见下")+"\n\n"
            +extractMessage(r1)+"\n\n"+extractMessage(r2)+"\n\n"+extractMessage(r3);
        return "\u0001"+envelope(ok,"{\"all_ok\":"+ok+"}",msg,null,
            ok?"":"VERIFY_FAILED");}
    static boolean topOk(String env){
        String e=env!=null&&env.startsWith("\u0001")?env.substring(1):env;
        return e!=null&&e.startsWith("{\"ok\":true");}
    static String extractMessage(String env){
        String marker="\"message\":";
        int i=env.indexOf(marker);
        if(i<0)return env;
        Object v=new Json.P(env.substring(i+marker.length())).val();
        return v==null?"":v.toString();}
    String listInterfaces(Map<String,Object> a){
        String dev=AiCore.arg(a,"device");
        Engine e=new Engine(p);
        StringBuilder msg=new StringBuilder();
        StringBuilder data=new StringBuilder("{\"interfaces\":[");
        boolean first=true;
        for(Device d:p.devices){
            if(dev.length()>0&&!d.name.equalsIgnoreCase(dev))continue;
            msg.append(d.name).append("（").append(d.model()).append("）\n");
            for(Iface f:d.ifaces){
                Link l=p.linkOf(d.id,f.parent.length()>0?f.parent:f.name);
                String peer="";
                if(l!=null){int oid=l.aDev==d.id?l.bDev:l.aDev;
                    Device o=p.dev(oid);
                    peer=o!=null?o.name+" "+(l.aDev==d.id?l.bIf:l.aIf):"";}
                Engine.IfaceState st=e.ifaceState(d,f);
                msg.append("  ").append(f.name).append(" ").append(st.text());
                if(f.hasIp())msg.append(" ").append(f.ip).append("/")
                    .append(Ip.prefixLen(f.mask));
                if(peer.length()>0)msg.append(" <-> ").append(peer);
                msg.append("\n");
                if(!first)data.append(",");first=false;
                data.append("{\"device\":").append(Json.q(d.name))
                    .append(",\"name\":").append(Json.q(f.name))
                    .append(",\"up\":").append(st.effectiveUp)
                    .append(",\"admin_up\":").append(st.adminUp)
                    .append(",\"effective_up\":").append(st.effectiveUp)
                    .append(",\"state_reason\":").append(Json.q(st.reason))
                    .append(",\"inactive\":").append(st.inactive)
                    .append(",\"ip\":").append(Json.q(f.ip))
                    .append(",\"mode\":").append(Json.q(st.mode))
                    .append(",\"vlan\":").append(st.vlan)
                    .append(",\"native_vlan\":").append(f.nativeVlan)
                    .append(",\"trunk_allowed\":")
                    .append(Json.q("trunk".equals(st.mode)?st.trunkAllowed:""))
                    .append(",\"peer\":").append(Json.q(peer)).append("}");}}
        data.append("]}");
        if(msg.length()==0)return "错误：找不到设备「"+dev+"」";
        return "\u0001"+envelope(true,data.toString(),msg.toString().trim(),null,"");}
    String listCommands(Map<String,Object> a){
        String role=AiCore.arg(a,"role").toLowerCase();
        String mode=AiCore.arg(a,"mode").toLowerCase();
        if(role.equals("pc")||role.equals("terminal"))
            return "\u0001"+envelope(true,"{\"role\":\"pc\"}",
                "PC 命令行可用命令：\n"+PcCmd.help(),null,"");
        DevType t=role.equals("switch")?DevType.SWITCH:DevType.ROUTER;
        Device tmp=new Device(99999,t==DevType.SWITCH?"Switch":"Router",t,0,0);
        Cli cli=new Cli(p,tmp);
        String[] modes=mode.length()>0?new String[]{mode}
            :new String[]{"user","priv","config","if"};
        StringBuilder msg=new StringBuilder(
            (t==DevType.SWITCH?"交换机":"路由器")+"可用命令（支持唯一前缀缩写）：\n");
        for(String m:modes){
            cli.mode=m;
            msg.append(cli.prompt()).append("\n");
            for(String c:cli.commandsForMode())
                msg.append("  ").append(c).append("\n");}
        return "\u0001"+envelope(true,
            "{\"role\":"+Json.q(t==DevType.SWITCH?"switch":"router")+"}",
            msg.toString().trim(),null,"");}
    String ospfNeighbors(Map<String,Object> a){
        String dev=AiCore.arg(a,"device");
        StringBuilder msg=new StringBuilder();boolean any=false;
        for(Device d:p.devices){
            if(dev.length()>0&&!d.name.equalsIgnoreCase(dev))continue;
            if(!d.ospfOn)continue;
            any=true;
            Cli cli=new Cli(p,d);
            msg.append(d.name).append(" OSPF 邻居：\n")
               .append(cli.showOspf(new String[]{"show","ip","ospf","neighbor"}))
               .append("\n");}
        if(!any)msg.append(dev.length()>0
            ?dev+" 未启用 OSPF":"（没有启用 OSPF 的路由器）");
        return "\u0001"+envelope(true,"{}",msg.toString().trim(),null,"");}
    String getServices(Map<String,Object> a){
        String dev=AiCore.arg(a,"device");
        StringBuilder msg=new StringBuilder();
        for(Device d:p.devices){
            if(dev.length()>0&&!d.name.equalsIgnoreCase(dev))continue;
            if(d.type==DevType.SERVER){
                msg.append(d.name).append(" 服务: Web=").append(d.httpOn?"开":"关")
                   .append(" DNS=").append(d.dnsOn?"开":"关")
                   .append(" DHCP=").append(d.dhcpServerOn?"开":"关")
                   .append(" 邮件=").append(d.mailOn?"开":"关")
                   .append(" FTP=").append(d.ftpOn?"开":"关")
                   .append(" TFTP=").append(d.tftpOn?"开":"关")
                   .append(" AAA=").append(d.aaaOn?"开":"关").append("\n");
                if(d.dhcpServerOn)msg.append("  DHCP池 ").append(d.dhcpStart)
                    .append(" - ").append(d.dhcpEnd).append(" 网关=")
                    .append(d.dhcpGateway).append(" DNS=").append(d.dhcpDns)
                    .append("\n");}
            if(!d.dhcpPools.isEmpty()){
                msg.append(d.name).append(" DHCP池：\n");
                for(DhcpPool pool:d.dhcpPools.values())
                    msg.append("  ").append(pool.name).append(" ").append(pool.net)
                       .append(" ").append(pool.mask).append(" 网关=")
                       .append(pool.gateway).append(" DNS=").append(pool.dns)
                       .append("\n");}
            if(!d.dhcpBindings.isEmpty())
                msg.append(d.name).append(" DHCP绑定: ").append(d.dhcpBindings)
                   .append("\n");}
        if(msg.length()==0)msg.append("（没有服务器/DHCP 服务）");
        return "\u0001"+envelope(true,"{}",msg.toString().trim(),null,"");}
    String changeLog(){
        StringBuilder msg=new StringBuilder("AI 变更日志（最近 "
            +CHANGE_LOG.size()+" 条"
            +(CHANGE_LOG_DROPPED>0?"，更早的 "+CHANGE_LOG_DROPPED
                +" 条已被截断（只保留最近 100 条）":"")+"）：\n");
        for(String l:CHANGE_LOG)msg.append(l).append("\n");
        if(CHANGE_LOG.isEmpty())msg.append("（暂无变更记录）");
        return "\u0001"+envelope(true,
            "{\"entries\":"+CHANGE_LOG.size()+",\"dropped\":"+CHANGE_LOG_DROPPED+"}",msg.toString().trim(),null,"");}
    String simRun(Map<String,Object> a){
        Device src=need(AiCore.arg(a,"src"));
        String dst=AiCore.arg(a,"dst");
        String proto=AiCore.arg(a,"proto");
        if(proto.length()==0)proto="ICMP";
        int port=(int)numArg(a,"port",0);
        int count=Math.max(1,Math.min(20,(int)numArg(a,"count",1)));
        Engine e=new Engine(p);
        Device target=p.devByName(dst);
        int ok=0;String lastReason="";ArrayList<String> hops=new ArrayList<String>();
        SimResult last=null;
        for(int i=0;i<count;i++){
            SimResult r;
            if(target!=null&&!proto.equalsIgnoreCase("ICMP"))
                r=e.complexPdu(src,target,proto.toUpperCase(),port);
            else r=e.ping(src,resolveDstIp(dst));
            if(r.ok)ok++;
            lastReason=r.reason;hops=r.hops;last=r;}
        String msg="模拟运行 "+proto+(port>0?" "+port:"")+" "+src.name
            +" -> "+dst+"：成功 "+ok+"/"+count
            +(hops.isEmpty()?"":"\n路径："+Labs.joinHops(hops))
            +"\n"+lastReason;
        return "\u0001"+envelope(ok==count,
            "{\"applied\":false,\"ok_count\":"+ok+",\"total\":"+count
            +",\"fault_device\":"+Json.q(last==null?"":last.faultDevice)
            +",\"fault_interface\":"+Json.q(last==null?"":last.faultIface)
            +",\"fault_code\":"+Json.q(last==null?"":last.faultCode)
            +",\"direction\":"+Json.q(last==null?"forward":last.direction)
            +",\"reached_destination\":"+(last!=null&&last.reachedDestination)+"}",
            msg,null,ok==count?"":"SIM_FAILED");}
    String checkGoal(Map<String,Object> a){
        String kind=AiCore.arg(a,"kind").toLowerCase();
        Engine e=new Engine(p);
        if(kind.equals("ping")){
            Device s=need(AiCore.arg(a,"src"));
            String dst=AiCore.arg(a,"dst");
            SimResult r=e.ping(s,resolveDstIp(dst));
            return "\u0001"+envelope(r.ok,"{\"goal_met\":"+r.ok+"}",
                "目标 ping "+s.name+" -> "+dst+"："+(r.ok?"已达成":"未达成")
                +"\n"+(r.ok?"路径："+Labs.joinHops(r.hops):"断点："+r.reason),
                null,r.ok?"":"GOAL_NOT_MET");}
        if(kind.equals("route")){
            Device d=need(AiCore.arg(a,"device"));
            String prefix=AiCore.arg(a,"prefix");
            for(RouteEntry r:e.routes(d))
                if(r.net.equals(prefix)||Ip.inSubnet(prefix,r.net,r.mask))
                    return "\u0001"+envelope(true,"{\"goal_met\":true}",
                        "目标路由已达成："+d.name+" "+r.code+" "+r.net+"/"
                        +Ip.prefixLen(r.mask)
                        +(r.nextHop.length()>0?" via "+r.nextHop:"")
                        +" "+r.iface,null,"");
            return "\u0001"+envelope(false,"{\"goal_met\":false}",
                "目标未达成："+d.name+" 路由表没有到达 "+prefix+" 的路由",
                null,"GOAL_NOT_MET");}
        if(kind.equals("vlan")){
            String v=verifyVlan();
            boolean ok=topOk(v)&&v.contains("\"status\":\"pass\"");
            return "\u0001"+envelope(ok,"{\"goal_met\":"+ok+"}",
                "VLAN 目标："+(ok?"已达成":"未达成")+"\n"+extractMessage(v),
                null,ok?"":"GOAL_NOT_MET");}
        // default: lab goal
        String lab=AiCore.arg(a,"lab");
        if(lab.length()==0)lab=curLabTitle;
        String r=executeInner("check_lab",a);
        boolean met=r.contains("完成度")&&!r.contains("✗");
        return "\u0001"+envelope(met,"{\"goal_met\":"+met+"}",
            "实验目标："+(met?"已达成":"未达成")+"\n"+r,null,
            met?"":"GOAL_NOT_MET");}
    String routingTable(Map<String,Object> a){
        Device d=need(AiCore.arg(a,"device"));
        String filter=AiCore.arg(a,"filter");
        Cli cli=new Cli(p,d);
        String table=filter.length()>0?cli.showRoute(filter,null):cli.showRoute();
        return "\u0001"+envelope(true,
            "{\"device\":"+Json.q(d.name)+",\"filter\":"+Json.q(filter)+"}",
            d.name+" 路由表"+(filter.length()>0?"（filter="+filter+"）":"")
            +"：\n"+table,null,"");}
    String subnetCalc(Map<String,Object> a){
        String cidr=AiCore.arg(a,"cidr");
        String[] parts=cidr.split("/");
        if(parts.length!=2||!Ip.valid(parts[0].trim()))
            return "错误：格式应为 IP/前缀，如 192.168.1.10/24";
        int prefix;
        try{prefix=Integer.parseInt(parts[1].trim());}
        catch(Exception e){return "错误：前缀应为 0-32";}
        if(prefix<0||prefix>32)return "错误：前缀应为 0-32";
        String ip=parts[0].trim(),mask=Ip.maskFromPrefix(prefix);
        long net=Ip.parse(Ip.network(ip,mask));
        long bcast=net|((~Ip.parse(mask))&0xFFFFFFFFL);
        long hosts=prefix>=31?0:(1L<<(32-prefix))-2;
        return ip+"/"+prefix+" 掩码 "+mask+"\n网络地址 "+Ip.fmt(net)
            +"\n广播地址 "+Ip.fmt(bcast)
            +"\n可用主机 "+(hosts>0?Ip.fmt(net+1)+" - "+Ip.fmt(bcast-1):"无")
            +"（"+hosts+" 台）";
    }
}
