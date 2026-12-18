package com.yuez.yutracer;
import java.util.*;

// v2.3 AI core (pure logic, JVM-testable): OpenAI-compatible providers,
// sessions, SSE streaming parse, function-calling tool definitions,
// topology context. No key is ever hardcoded or logged; providers are
// stored only in app-private preferences by MainActivity.
class AiCore {
    static class Provider {
        String id="",name="",baseUrl="",apiKey="",model="";boolean enabled=true;
        String temperature="",maxTokens="",extraHeaders="";
        String protocol="openai",proxy="",customBody="",chatPath="";
        boolean responseApi=false,passReasoning=false,showBalance=false;
        // v3.0.0: context length defaults to 1M for every new
        // provider/model; editable per provider and per model.
        int contextLength=UiTokens.CONTEXT_DEFAULT;
        java.util.HashMap<String,String> modelCfg=new java.util.HashMap<String,String>();
        java.util.HashMap<String,String> modelNames=new java.util.HashMap<String,String>();
        java.util.HashMap<String,Integer> modelCtx=new java.util.HashMap<String,Integer>();
        ArrayList<String> models=new ArrayList<String>();
        ArrayList<String> favModels=new ArrayList<String>();
        Provider(){}
        Provider(String n,String u){name=n;baseUrl=u;id="p"+System.nanoTime();}
    }

    // ---- v3.0.0 model list merge (fetch never replaces) ----
    // Fetching only OFFERS models; the user ticks which to add.
    // Already-added models, favourites, the default model and
    // per-model edits are never cleared or overwritten by a
    // refresh. Returns how many were newly added.
    static int addSelectedModels(Provider p,ArrayList<String> fetched,
            java.util.Set<String> selected){
        int added=0;
        for(String m:fetched){
            if(m==null||m.trim().length()==0)continue;
            String id=m.trim();
            if(selected!=null&&!selected.contains(id))continue;
            if(p.models.contains(id))continue;
            p.models.add(id);added++;
            if(!p.modelCtx.containsKey(id))
                p.modelCtx.put(id,p.contextLength>0
                    ?p.contextLength:UiTokens.CONTEXT_DEFAULT);
        }
        if(p.model.length()==0&&!p.models.isEmpty())
            p.model=p.models.get(0);
        return added;
    }
    static ArrayList<String> filterModels(ArrayList<String> list,String q){
        ArrayList<String> out=new ArrayList<String>();
        String needle=q==null?"":q.trim().toLowerCase();
        for(String m:list)
            if(needle.length()==0||m.toLowerCase().contains(needle))
                out.add(m);
        return out;
    }
    // Old data without a stored value migrates to 1M; a value the
    // user already set (any positive number) is kept untouched.
    static int migrateContextLength(int stored){
        return stored>0?stored:UiTokens.CONTEXT_DEFAULT;
    }
    static int modelContextLength(Provider p,String model){
        Integer v=p.modelCtx.get(model);
        if(v!=null&&v.intValue()>0)return v.intValue();
        return migrateContextLength(p.contextLength);
    }
    static String modelDisplayName(Provider p,String model){
        String n=p.modelNames.get(model);
        return n!=null&&n.trim().length()>0?n.trim():model;
    }
    static String contextLabel(int n){
        if(n>=1000000)return (n%1000000==0?(n/1000000)+"M"
            :String.format(java.util.Locale.US,"%.1fM",n/1000000.0))
            +" 上下文";
        if(n>=1000)return (n/1000)+"K 上下文";
        return n+" 上下文";
    }
    // Fullscreen-editor draft round trip: edited text + cursor
    // come back clamped to the new length; sending clears both.
    static int[] clampSelection(String text,int selS,int selE){
        int len=text==null?0:text.length();
        int a=Math.max(0,Math.min(len,selS));
        int b=Math.max(0,Math.min(len,selE));
        return new int[]{Math.min(a,b),Math.max(a,b)};
    }
    // v2.7.5: one AI turn = ONE assistant Msg whose segments array holds
    // thinking/text/tool pieces in order. Tool execution never splits a
    // reply into multiple messages (Yue: 执行工具就分开了).
    static class Seg {
        String kind="assistant"; // assistant | tool | nudge
        String content="",thinking="",toolCallsJson="";
        String toolId="",toolName="",toolArgs="";
        long thinkMs=0;
        Seg(){}
        Seg(String k,String c){kind=k;content=c;}
    }
    static class Msg {
        String role="",content="",toolId="",toolName="",toolArgs="",toolCallsJson="",thinking="";
        String inject="";long ts=System.currentTimeMillis();long thinkMs=0;
        boolean starred=false;
        boolean done=true; // assistant turn finished (action row shown)
        int tokIn=0,tokOut=0; // summed SSE usage.prompt/completion_tokens
        boolean tokEst=false; // true if any round had no usage (estimated)
        // v3.0.2 figure-2 token line, persisted per turn:
        // steps = model rounds + tool executions; ctx/cached are
        // the LAST round's usage (prompt+completion or total, and
        // that round's cache-hit tokens); speed = summed completion
        // / summed generation seconds.
        int tokSteps=0,tokCtx=0,tokCached=0;
        long tokGenMs=0;
        ArrayList<Seg> segments=new ArrayList<Seg>();
        Msg(){}
        Msg(String r,String c){role=r;content=c;}
    }
    static Seg assistantSeg(String content,String thinking,long thinkMs,String toolCallsJson){
        Seg g=new Seg("assistant",content==null?"":content);
        g.thinking=thinking==null?"":thinking;g.thinkMs=thinkMs;
        g.toolCallsJson=toolCallsJson==null?"":toolCallsJson;return g;}
    static Seg toolSeg(String id,String name,String args,String result){
        Seg g=new Seg("tool",result==null?"":result);
        g.toolId=id==null?"":id;g.toolName=name==null?"":name;
        g.toolArgs=args==null?"":args;return g;}
    static void addSeg(Msg m,Seg g){synchronized(m.segments){m.segments.add(g);}}
    static ArrayList<Seg> segsSnapshot(Msg m){
        synchronized(m.segments){return new ArrayList<Seg>(m.segments);}}
    // whole-turn visible text (copy/quote/tokens/favourites)
    static String turnText(Msg m){
        if(m.segments==null||m.segments.isEmpty())
            return m.content==null?"":m.content;
        StringBuilder b=new StringBuilder();
        for(Seg g:segsSnapshot(m))
            if(g.kind.equals("assistant")&&g.content.trim().length()>0){
                if(b.length()>0)b.append("\n\n");b.append(g.content.trim());}
        return b.toString();}
    // hide empty thinking and 已思考 0.0s noise
    static boolean showThinking(Seg g){
        return g.thinking!=null&&g.thinking.trim().length()>0&&g.thinkMs>=100;}
    static boolean isNudge(Msg m){
        return m.role.equals("user")&&m.content!=null
            &&m.content.startsWith("继续刚才没说完");}
    // legacy history: consecutive assistant/tool(/nudge) messages merge
    // into one turn Msg with segments, order preserved
    static void mergeTurns(Session s){
        ArrayList<Msg> out=new ArrayList<Msg>();
        Msg turn=null;
        for(Msg m:new ArrayList<Msg>(s.msgs)){
            if(m.role.equals("assistant")||m.role.equals("tool")||isNudge(m)){
                if(turn==null){turn=new Msg("assistant","");
                    turn.ts=m.ts;turn.done=true;out.add(turn);}
                turn.starred=turn.starred||m.starred;
                turn.tokIn+=m.tokIn;turn.tokOut+=m.tokOut;
                turn.tokEst=turn.tokEst||m.tokEst;
                turn.tokSteps+=m.tokSteps;turn.tokGenMs+=m.tokGenMs;
                if(m.tokCtx>0)turn.tokCtx=m.tokCtx;
                if(m.tokCached>0)turn.tokCached=m.tokCached;
                if(m.role.equals("tool")){
                    if(m.segments!=null&&!m.segments.isEmpty())
                        for(Seg g:segsSnapshot(m))addSeg(turn,g);
                    else addSeg(turn,toolSeg(m.toolId,m.toolName,m.toolArgs,m.content));
                }else if(isNudge(m)){
                    addSeg(turn,new Seg("nudge",m.content));
                }else if(m.segments!=null&&!m.segments.isEmpty()){
                    for(Seg g:segsSnapshot(m))addSeg(turn,g);
                    if(!m.done)turn.done=false;
                }else{
                    addSeg(turn,assistantSeg(m.content,m.thinking,m.thinkMs,m.toolCallsJson));
                }
            }else{turn=null;out.add(m);}
        }
        for(Msg m:out)if(m.role.equals("assistant")){
            m.content=turnText(m);
            long tms=0;StringBuilder th=new StringBuilder();
            for(Seg g:segsSnapshot(m)){tms+=g.thinkMs;
                if(g.thinking!=null&&g.thinking.trim().length()>0){
                    if(th.length()>0)th.append("\n");th.append(g.thinking);}}
            m.thinkMs=tms;m.thinking=th.toString();}
        synchronized(s.msgs){s.msgs.clear();s.msgs.addAll(out);}
    }
    // v2.9.6: AI navigate never stacks pages. One tool page at a
    // time: navigating again first exits the previous page
    // (replace, depth stays <=1); turn end returns to AI dialogue.
    static class NavSession{
        String current="ai";boolean away=false;int depth=0;
        // returns previous page to exit first, or "" if none
        String navigate(String target,boolean busy){
            String exit=away?current:"";
            current=target;
            away=busy&&!target.equals("ai");
            depth=away?1:0;
            return exit;}
        String finish(){String exit=away?current:"";
            current="ai";away=false;depth=0;return exit;}
    }
    static final int RENDER_WINDOW=30;
    // Only the most recent N messages build views on entry; earlier
    // ones load on scroll-up. Returns [fromIndex, msgs.size()).
    static int renderFrom(int total,int limit){
        return Math.max(0,total-Math.max(1,limit));}
    // v2.9.8 fold rule (Yue clarified): each CONTIGUOUS run of
    // tool segments folds in place into ONE line with that run's
    // total — never merged across a text/thinking segment to the
    // front, and never "two per fold". Only the latest 2 tool
    // cards of the turn stay exposed; if they sit inside the last
    // run, the rest of that run folds into its one line.
    static final int TOOL_SHOW_LATEST=2;
    static boolean[] toolVisible(ArrayList<Seg> segs){
        boolean[] vis=new boolean[segs.size()];
        int left=TOOL_SHOW_LATEST;
        for(int i=segs.size()-1;i>=0&&left>0;i--)
            if(segs.get(i).kind.equals("tool")){vis[i]=true;left--;}
        return vis;}
    static boolean segInvisible(Seg g){
        if(g.kind.equals("nudge"))return true;
        return g.kind.equals("assistant")
            &&g.content.trim().length()==0&&!showThinking(g);}
    // counts[i] > 0 => a fold line at seg i folding counts[i]
    // contiguous tool cards of that run (in place).
    static int[] toolFoldLineCounts(ArrayList<Seg> segs){
        int[] counts=new int[segs.size()];
        boolean[] vis=toolVisible(segs);
        int i=0;
        while(i<segs.size()){
            if(!segs.get(i).kind.equals("tool")){i++;continue;}
            int firstFold=-1,folded=0,j=i;
            while(j<segs.size()
                    &&(segs.get(j).kind.equals("tool")
                        ||segInvisible(segs.get(j)))){
                if(segs.get(j).kind.equals("tool")&&!vis[j]){
                    if(firstFold<0)firstFold=j;folded++;}
                j++;}
            if(firstFold>=0)counts[firstFold]=folded;
            i=j;}
        return counts;}
    static int toolFoldCount(ArrayList<Seg> segs){
        boolean[] vis=toolVisible(segs);int n=0;
        for(int i=0;i<segs.size();i++)
            if(segs.get(i).kind.equals("tool")&&!vis[i])n++;
        return n;}
    // Adjacent thinking segments merge the same way: one
    // "已思考 <total>" line in place, bodies concatenated.
    // A seg carrying text ends the group (its thinking joins,
    // then its text renders after the merged line).
    static class ThinkGroup{int first;long ms=0;String body="";}
    static java.util.HashMap<Integer,ThinkGroup> thinkGroups(
            ArrayList<Seg> segs){
        java.util.HashMap<Integer,ThinkGroup> out=
            new java.util.HashMap<Integer,ThinkGroup>();
        int i=0;
        while(i<segs.size()){
            Seg g=segs.get(i);
            if(!g.kind.equals("assistant")||!showThinking(g)){i++;continue;}
            ThinkGroup tg=new ThinkGroup();tg.first=i;
            StringBuilder body=new StringBuilder();
            int j=i;
            while(j<segs.size()){
                Seg h=segs.get(j);
                if(h.kind.equals("assistant")&&showThinking(h)){
                    tg.ms+=h.thinkMs;
                    if(body.length()>0)body.append("\n");
                    body.append(h.thinking.trim());
                    j++;
                    if(h.content.trim().length()>0)break;
                    continue;}
                if(segInvisible(h)){j++;continue;}
                break;}
            tg.body=body.toString();
            out.put(i,tg);
            i=Math.max(j,i+1);}
        return out;}
    static boolean[] thinkSkip(ArrayList<Seg> segs){
        boolean[] skip=new boolean[segs.size()];
        for(ThinkGroup tg:thinkGroups(segs).values()){
            // every thinking seg after the group first is merged in
            boolean seenFirst=false;
            for(int i=tg.first;i<segs.size();i++){
                Seg h=segs.get(i);
                if(h.kind.equals("assistant")&&showThinking(h)){
                    if(seenFirst)skip[i]=true;seenFirst=true;
                    if(h.content.trim().length()>0)break;
                    continue;}
                if(segInvisible(h))continue;
                break;}}
        return skip;}
    // v2.9.7 crash/interrupt recovery: an assistant seg may carry
    // tool_calls whose results never landed (killed mid-tool).
    // Fill missing tool results so the wire history stays valid
    // and 继续 can resume instead of the API rejecting the turn.
    static int repairDanglingToolCalls(Session s){
        int fixed=0;
        for(Msg m:snapshot(s)){
            if(!m.role.equals("assistant"))continue;
            ArrayList<Seg> segs=segsSnapshot(m);
            java.util.HashSet<String> answered=new java.util.HashSet<String>();
            for(Seg g:segs)if(g.kind.equals("tool"))answered.add(g.toolId);
            for(Seg g:segs){
                if(!g.kind.equals("assistant")||g.toolCallsJson.length()==0)continue;
                try{for(Object o:Json.list(new Json.P(g.toolCallsJson).val())){
                    Map<String,Object> c=Json.map(o);
                    String id=Json.str(c,"id");
                    Map<String,Object> fn=Json.map(c.get("function"));
                    if(id.length()>0&&!answered.contains(id)){
                        addSeg(m,toolSeg(id,Json.str(fn,"name"),
                            Json.str(fn,"arguments"),
                            "错误：应用中断，工具未返回结果（恢复时补齐，继续时请先确认当前状态）"));
                        answered.add(id);fixed++;}}
                }catch(Exception ignore){}
            }
        }
        return fixed;}
    // v2.9.7: after process death / unexpected exit, an unfinished
    // turn (done=false, live-streamed partial kept) or a trailing
    // user msg with no reply is recovered as interrupted, with the
    // 继续 affordance. Returns true if continue should be offered.
    static boolean recoverUnfinished(Session s){
        ArrayList<Msg> msgs=snapshot(s);
        if(msgs.isEmpty())return false;
        repairDanglingToolCalls(s);
        boolean recovered=false;
        for(Msg m:msgs){
            if(m.role.equals("assistant")&&!m.done){
                m.done=true;m.content=turnText(m);recovered=true;
                String t=turnText(m);
                if(!t.contains("任务中断"))
                    addSeg(m,assistantSeg(
                        "任务中断（应用退出或意外中断）。已生成内容与已完成的操作都保留着，点下方「继续」可接着做完。",
                        "",0,""));
                m.content=turnText(m);
            }
        }
        if(recovered)return true;
        Msg last=msgs.get(msgs.size()-1);
        if(last.role.equals("user")&&!isNudge(last))return true;
        if(last.role.equals("assistant")
            &&turnText(last).contains("任务中断（"))return true;
        return false;}
    static int turnCount(Session s){
        int n=0;boolean anyAi=false;
        for(Msg m:snapshot(s)){if(m.role.equals("user")&&!isNudge(m))n++;
            if(m.role.equals("assistant"))anyAi=true;}
        return n>0?n:(anyAi?1:0);}
    static class Session {
        String id="",title="主对话";boolean pinned=false;
        ArrayList<Msg> msgs=new ArrayList<Msg>();
        Session(){id="s"+System.nanoTime();}
    }
    static class ToolCall { String id="",name="",args=""; }
    static class StreamState {
        StringBuilder content=new StringBuilder();
        StringBuilder thinking=new StringBuilder();
        TreeMap<Integer,ToolCall> calls=new TreeMap<Integer,ToolCall>();
        String finish="";String error="";long thinkStart=0,thinkEnd=0;
        boolean sawDone=false;int lines=0;
        int promptTokens=0,completionTokens=0; // SSE usage chunk
        int totalTokens=0,cachedTokens=0,cacheMissTokens=0;
        long thinkMs(){return thinkStart>0&&thinkEnd>thinkStart?thinkEnd-thinkStart:0;}
    }

    static final String DEFAULT_SYSTEM_PROMPT =
        "你是 YuTracer 的网络实验助手，服务于《计算机网络基础》课程的学生。\n"
        +"规则：\n"
        +"1. 始终用中文回答，讲解简短清楚，面向学生，先结论后原因。\n"
        +"2. 回答或操作前，先用工具读取真实状态：get_topology 看拓扑，get_device_config 看设备配置；不要凭记忆猜。\n"
        +"3. 排障流程：先诊断（ping_test / traceroute_test / run_cli 执行 show 命令确认断点），再修复（run_cli 下发 IOS 格式命令，或 set_pc_ip / add_link 等工具），最后复测（再次 ping_test，并用 check_lab 检查实验目标），汇报改了什么、验证结果如何。\n"
        +"4. 需要操作时直接调用工具，不要口头询问用户去做；工具失败时根据返回的错误修正参数后重试。\n"
        +"5. 绝不编造拓扑中不存在的设备名、IP、端口；不确定就先用工具查。\n"
        +"6. 配置命令用 Cisco IOS 格式，逐行下发，注意先 enable、configure terminal 进入对应模式。\n"
        +"7. 尊重用户的权限设置：写操作被拒绝时立即停止，说明被拒绝了什么、用户可以手动怎么做，不要换方式绕过。\n"
        +"8. 没有工具验证通过之前，不要声称已修好/已通；验证失败就如实说断点在哪。\n"
        +"9. 用户要求搭建/添加拓扑（加路由器、交换机、PC 并连线）时，直接调用 build_topology 一次建好全部设备与连线（不要逐个 add_device 慢慢加，更不要只口头描述）；建好后用 auto_layout 排整齐，再按需 run_cli/set_pc_ip 配置，最后 ping_test 验证并汇报设备清单。\n"
        +"10. 先验证再修改、改前先快照：动手改配置前先 verify_all/verify_routing/verify_vlan/ping_matrix 确认现状，并 snapshot_create 留回滚点；改完立刻复测（verify_* + ping_test/check_goal），用 get_config_diff 核对改动，出问题 snapshot_restore。\n"
        +"11. 工具返回统一信封 {ok,data,message,warnings,error_code}：ok=false 或 applied:false 都不算成功，绝不能声称已生效；先读 warnings/error_code 修正后重试。不确定的命令先 list_commands（分 router/switch/pc），不确定的接口先 list_interfaces，路由先 get_routing_table，OSPF 先 get_ospf_neighbors，服务器先 get_services。\n"
        +"12. 下发多行 CLI 前可用 run_cli dry_run=true 预演、stop_on_error=true 遇错即停；sim_run 模拟流量，改动历史看 get_change_log。\n"
        +"";

    // single main conversation: merge every legacy session into the
    // pinned main one (chronological), drop the rest. All sends then
    // share one continuous context.
    static Session mergeToMain(ArrayList<Session> list){
        Session main=null;
        for(Session x:list)if(x.pinned||x.id.equals("main")){main=x;break;}
        if(main==null){main=new Session();}
        main.id="main";main.title="主对话";main.pinned=true;
        ArrayList<Msg> all=new ArrayList<Msg>();
        for(Session x:list)all.addAll(x.msgs);
        Collections.sort(all,(a,b)->Long.compare(a.ts,b.ts));
        main.msgs=all;
        mergeTurns(main);
        list.clear();list.add(main);
        return main;
    }
    // v3.0.2: main stays pinned on top, other sessions are KEPT
    // (history drawer switch/delete). Never merge them away.
    static Session ensureMain(ArrayList<Session> list){
        Session main=null;
        for(Session x:list)if(x.pinned||x.id.equals("main")){main=x;break;}
        if(main==null){main=new Session();}
        main.id="main";main.title="主对话";main.pinned=true;
        list.remove(main);list.add(0,main);
        return main;
    }
    // + button: brand-new empty session right under pinned main;
    // every existing conversation is preserved untouched.
    static Session newSession(ArrayList<Session> list){
        ensureMain(list);
        Session s=new Session();
        s.id="s"+System.nanoTime();s.title="新对话";s.pinned=false;
        list.add(Math.min(1,list.size()),s);
        return s;
    }
    static Session sessionById(ArrayList<Session> list,String id){
        for(Session x:list)if(x.id.equals(id))return x;
        return ensureMain(list);
    }
    // ---- token usage parsing / formatting (figure-2 line) ----
    static int usageNum(Map<String,Object> u,String... keys){
        for(String k:keys){int v=Json.num(u,k,0);if(v>0)return v;}
        return 0;
    }
    static void parseUsage(Map<String,Object> usage,StreamState st){
        if(usage==null||usage.isEmpty())return;
        int p=usageNum(usage,"prompt_tokens","input_tokens");
        int c=usageNum(usage,"completion_tokens","output_tokens");
        int t=usageNum(usage,"total_tokens");
        if(p>0)st.promptTokens=p;
        if(c>0)st.completionTokens=c;
        if(t>0)st.totalTokens=t;
        int cached=usageNum(usage,"prompt_cache_hit_tokens",
            "cached_tokens","cache_read_input_tokens",
            "prompt_cache_hit","cache_hit_tokens");
        if(cached==0)cached=usageNum(
            Json.map(usage.get("prompt_tokens_details")),"cached_tokens");
        if(cached==0)cached=usageNum(
            Json.map(usage.get("input_tokens_details")),"cached_tokens");
        if(cached>0)st.cachedTokens=cached;
        int miss=usageNum(usage,"prompt_cache_miss_tokens",
            "cache_miss_tokens");
        if(miss>0)st.cacheMissTokens=miss;
    }
    static boolean hasUsage(StreamState st){
        return st.promptTokens>0||st.completionTokens>0
            ||st.totalTokens>0;
    }
    // last-round context total: total_tokens wins, else prompt+completion
    static int ctxOf(StreamState st){
        return st.totalTokens>0?st.totalTokens
            :st.promptTokens+st.completionTokens;
    }
    static String fmtTok(long n){
        if(n<1000)return ""+n;
        if(n<1000000)return String.format(java.util.Locale.US,
            "%.1fK",n/1000.0);
        return String.format(java.util.Locale.US,"%.1fM",n/1000000.0);
    }
    static int stepsOf(Msg m){
        if(m.tokSteps>0)return m.tokSteps;
        int n=0;
        for(Seg g:segsSnapshot(m))
            if(g.kind.equals("tool")||g.kind.equals("assistant"))n++;
        return Math.max(1,n);
    }
    static double tokSpeed(Msg m){
        if(m.tokOut<=0||m.tokGenMs<=0)return 0;
        return m.tokOut/(m.tokGenMs/1000.0);
    }
    // "153 步 · 325.6 tok/s · 440.8K 上下文（已缓存 439.4K）"
    // No supplier usage => explicit estimate / dash, never fake.
    static String tokenLine(Msg m){
        StringBuilder b=new StringBuilder();
        b.append(stepsOf(m)).append(" 步 · ");
        double sp=tokSpeed(m);
        if(sp>0)b.append(String.format(java.util.Locale.US,
            "%.1f",sp)).append(" tok/s");
        else b.append("— tok/s");
        if(m.tokEst)b.append("（估算）");
        b.append(" · ");
        if(m.tokCtx>0){
            b.append(fmtTok(m.tokCtx)).append(" 上下文");
            if(m.tokCached>0)b.append("（已缓存 ")
                .append(fmtTok(m.tokCached)).append("）");
        }else b.append("上下文 —");
        return b.toString();
    }
    static ArrayList<Msg> snapshot(Session s){
        synchronized(s.msgs){return new ArrayList<Msg>(s.msgs);}
    }
    static void addMsg(Session s,Msg m){synchronized(s.msgs){s.msgs.add(m);}}
    static String normalizeBase(String u){
        if(u==null)return "";
        String s=u.trim();
        while(s.endsWith("/"))s=s.substring(0,s.length()-1);
        if(s.endsWith("/chat/completions"))s=s.substring(0,s.length()-"/chat/completions".length());
        if(s.endsWith("/models"))s=s.substring(0,s.length()-"/models".length());
        return s;
    }
    static String chatUrl(String base){return normalizeBase(base)+"/chat/completions";}
    static String chatUrl(Provider p){
        if(p.chatPath!=null&&p.chatPath.trim().length()>0){
            String cp=p.chatPath.trim();
            return normalizeBase(p.baseUrl)+(cp.startsWith("/")?cp:"/"+cp);}
        return normalizeBase(p.baseUrl)+(p.responseApi?"/responses":"/chat/completions");}
    static String modelsUrl(String base){return normalizeBase(base)+"/models";}

    // ---- tool definitions (OpenAI function calling) ----
    static String tool(String name,String desc,String props,String required){
        return "{\"type\":\"function\",\"function\":{\"name\":"+Json.q(name)
            +",\"description\":"+Json.q(desc)
            +",\"parameters\":{\"type\":\"object\",\"properties\":{"+props+"}"
            +(required.length()>0?",\"required\":["+required+"]":"")+"}}}";
    }
    static String prop(String n,String type,String desc){
        return Json.q(n)+":{\"type\":\""+type+"\",\"description\":"+Json.q(desc)+"}";
    }
    static final String[] ALL_TOOLS={"get_topology","get_device_config","run_cli",
        "ping_test","traceroute_test","check_lab","add_device","remove_device",
        "add_link","remove_link","set_pc_ip","save_project","move_device",
        "rename_device","copy_device","add_note","remove_note","clear_canvas",
        "fit_view","set_interface","pc_cmd","set_pc_dhcp","server_service",
        "send_pdu","sim_step","list_labs","open_lab","reset_lab","quiz_state",
        "list_projects","open_project","save_project_as","export_project",
        "import_project","delete_project","get_settings","set_setting","subnet_calc",
        "build_topology","auto_layout","select_device","open_device_page",
        "undo","redo","screenshot_topology","web_search",
        "snapshot_create","snapshot_list","snapshot_restore","get_config_diff",
        "verify_routing","verify_vlan","ping_matrix","verify_all",
        "list_interfaces","list_commands","get_ospf_neighbors","get_services",
        "get_change_log","sim_run",
        "check_goal",
        "get_routing_table"
        };
    static String toolsJson(){return toolsJson(null);}
    static String toolsJson(java.util.Set<String> disabled){
        StringBuilder b=new StringBuilder("[");
        String[] ts={
            tool("get_topology","读取当前拓扑：全部设备、接口 IP、连线与链路状态","", ""),
            tool("get_device_config","读取一台设备的完整配置（接口/VLAN/路由/RIP/OSPF/ACL/NAT/DHCP）",
                prop("device","string","设备名，如 R1"),"\"device\""),
            tool("run_cli","在路由器/交换机上逐行执行 IOS 命令，结构化返回每行 ok/output；dry_run=true 只预演不应用，stop_on_error=true 遇错即停。返回信封含 data.applied",
                prop("device","string","设备名")+","+prop("commands","string","命令，每行一条")+","
                +prop("dry_run","boolean","true=预演不应用，可空")+","
                +prop("stop_on_error","boolean","true=第一条失败即停，可空"),
                "\"device\",\"commands\""),
            tool("ping_test","从一台设备 ping 目标 IP 或设备，返回通断、路径与断点原因",
                prop("src","string","源设备名")+","+prop("dst","string","目标 IP 或设备名"),
                "\"src\",\"dst\""),
            tool("traceroute_test","从一台设备 traceroute 到目标，返回逐跳路径与断点",
                prop("src","string","源设备名")+","+prop("dst","string","目标 IP 或设备名"),
                "\"src\",\"dst\""),
            tool("check_lab","检查实验目标完成情况（不填则查当前打开的实验）",
                prop("lab","string","实验标题或 id，可空"),""),
            tool("add_device","在画布添加设备 type=router/switch/pc/laptop/server/hub/wireless/asa/cloud/access_point，可指定型号与坐标，不填坐标自动找空位",
                prop("type","string","设备类型")+","+prop("name","string","名称，可空")+","
                +prop("model","string","型号如 2811/2960-24TT/PC-PT，可空")+","
                +prop("x","number","画布 x 坐标，可空")+","
                +prop("y","number","画布 y 坐标，可空"),
                "\"type\""),
            tool("remove_device","删除一台设备及其连线",
                prop("device","string","设备名"),"\"device\""),
            tool("add_link","连接两台设备（端口可空=自动选空闲口，cable 可空=自动）",
                prop("a","string","设备A")+","+prop("b","string","设备B")+","
                +prop("a_port","string","A端口，可空")+","+prop("b_port","string","B端口，可空")+","
                +prop("cable","string","straight/cross/fiber，可空"),
                "\"a\",\"b\""),
            tool("remove_link","删除两台设备之间的连线",
                prop("a","string","设备A")+","+prop("b","string","设备B"),"\"a\",\"b\""),
            tool("set_pc_ip","给 PC/笔记本/服务器设置 IP/掩码/网关/DNS",
                prop("device","string","设备名")+","+prop("ip","string","IP 地址")+","
                +prop("mask","string","掩码，可空默认 /24")+","+prop("gateway","string","网关，可空")+","
                +prop("dns","string","DNS，可空"),
                "\"device\",\"ip\""),
            tool("save_project","保存当前项目到我的项目","",""),
            tool("move_device","移动设备到画布坐标 x,y",
                prop("device","string","设备名")+","+prop("x","number","x")+","+prop("y","number","y"),
                "\"device\",\"x\",\"y\""),
            tool("rename_device","重命名设备",
                prop("device","string","原名")+","+prop("name","string","新名"),"\"device\",\"name\""),
            tool("copy_device","复制一台设备（含配置）",
                prop("device","string","设备名"),"\"device\""),
            tool("add_note","在画布添加注释便利贴",
                prop("text","string","注释文字"),"\"text\""),
            tool("remove_note","删除注释（按文字匹配）",
                prop("text","string","注释文字"),"\"text\""),
            tool("clear_canvas","清空画布全部设备/连线/注释","",""),
            tool("fit_view","复位/适配画布视图","",""),
            tool("set_interface","设置接口 IP/掩码/开关（路由器交换机）",
                prop("device","string","设备名")+","+prop("port","string","接口名")+","
                +prop("ip","string","IP，可空")+","+prop("mask","string","掩码，可空")+","
                +prop("up","boolean","true=开启 false=关闭，可空"),
                "\"device\",\"port\""),
            tool("pc_cmd","在 PC/笔记本/服务器上执行命令（ping/ipconfig/tracert/arp/nslookup/netstat/route print）",
                prop("device","string","设备名")+","+prop("command","string","命令"),
                "\"device\",\"command\""),
            tool("set_pc_dhcp","让终端改 DHCP 自动获取并立即请求地址",
                prop("device","string","设备名"),"\"device\""),
            tool("server_service","开关/配置服务器服务 service=web/dns/dhcp/mail/ftp/tftp/aaa，value 可填网页文字或域名等",
                prop("device","string","服务器名")+","+prop("service","string","服务名")+","
                +prop("on","boolean","开/关")+","+prop("value","string","配置值，可空"),
                "\"device\",\"service\",\"on\""),
            tool("send_pdu","发送简单/复杂 PDU 并打开模拟面板 proto=ICMP/TCP/UDP",
                prop("src","string","源设备")+","+prop("dst","string","目标设备")+","
                +prop("proto","string","协议，可空默认 ICMP")+","+prop("port","number","端口，可空"),
                "\"src\",\"dst\""),
            tool("sim_step","模拟单步前进（需先 send_pdu）","",""),
            tool("list_labs","列出全部实验（课程作业+章节实验）","",""),
            tool("open_lab","打开一个实验拓扑",
                prop("lab","string","实验标题或 id"),"\"lab\""),
            tool("reset_lab","重置当前实验为初始拓扑","",""),
            tool("quiz_state","查看实验知识自测答对状态",
                prop("lab","string","实验标题或 id，可空"),""),
            tool("list_projects","列出我的项目","",""),
            tool("open_project","打开一个已保存项目",
                prop("name","string","项目名"),"\"name\""),
            tool("save_project_as","另存为新项目名",
                prop("name","string","新项目名"),"\"name\""),
            tool("export_project","导出当前项目 JSON（存文件并返回信息）","",""),
            tool("import_project","导入项目 JSON 字符串为当前项目",
                prop("json","string","项目 JSON"),"\"json\""),
            tool("delete_project","删除一个已保存项目",
                prop("name","string","项目名"),"\"name\""),
            tool("get_settings","读取应用设置（主题/密度/标签/权限等）","",""),
            tool("set_setting","修改设置 key=theme/density/port_labels/name_labels/model_labels/auto_port/sim_speed/permission",
                prop("key","string","设置项")+","+prop("value","string","值"),
                "\"key\",\"value\""),
            tool("subnet_calc","子网计算：给 IP/前缀算网络/广播/主机范围",
                prop("cidr","string","如 192.168.1.10/24"),"\"cidr\""),
            tool("build_topology","一次在画布建好整个拓扑：批量添加设备并连线。devices=[{type,name,model,x,y}]，links=[{a,b,a_port,b_port,cable}]（端口/线缆可空自动选）。用户要搭建拓扑时优先用它",
                "\"devices\":{\"type\":\"array\",\"description\":\"设备数组\",\"items\":{\"type\":\"object\",\"properties\":{\"type\":{\"type\":\"string\"},\"name\":{\"type\":\"string\"},\"model\":{\"type\":\"string\"},\"x\":{\"type\":\"number\"},\"y\":{\"type\":\"number\"}}}},"
                +"\"links\":{\"type\":\"array\",\"description\":\"连线数组\",\"items\":{\"type\":\"object\",\"properties\":{\"a\":{\"type\":\"string\"},\"b\":{\"type\":\"string\"},\"a_port\":{\"type\":\"string\"},\"b_port\":{\"type\":\"string\"},\"cable\":{\"type\":\"string\"}}}},"
                +prop("clear","boolean","true=先清空画布再建，可空"),
                "\"devices\""),
            tool("auto_layout","把画布全部设备自动排整齐（路由器上层、交换机中层、终端下层）","",""),
            tool("select_device","在画布选中一台设备（高亮显示）",
                prop("device","string","设备名"),"\"device\""),
            tool("open_device_page","请求打开设备详情页（工具期间禁止跳页：不会真的打开，以免中断对话；看配置用 get_device_config）",
                prop("device","string","设备名"),"\"device\""),
            tool("undo","撤销上一步 AI 工具操作","",""),
            tool("redo","重做刚撤销的 AI 工具操作","",""),
            tool("screenshot_topology","拓扑快照摘要：设备位置/连线/链路状态一览（等同截图文字版）","",""),
            tool("web_search","联网搜索外部资料（Bing），返回标题/摘要/链接；拓扑事实仍须用本地工具验证",
                prop("query","string","搜索关键词"),"\"query\""),
            tool("snapshot_create","改配置前创建拓扑快照（回滚点）",
                prop("name","string","快照名，可空自动命名"),""),
            tool("snapshot_list","列出全部快照","",""),
            tool("snapshot_restore","恢复到指定快照",
                prop("name","string","快照名"),"\"name\""),
            tool("get_config_diff","对比当前配置与快照（不填=上一步操作前）的差异",
                prop("snapshot","string","快照名，可空"),""),
            tool("verify_routing","验证路由：静态下一跳可达性、OSPF/RIP/EIGRP 宣告与邻居；可带 src/dst 实测",
                prop("src","string","源设备，可空")+","+prop("dst","string","目标，可空"),""),
            tool("verify_vlan","验证 VLAN：成员端口 inactive、trunk allowed、SVI 状态","",""),
            tool("ping_matrix","全部终端两两 ping 矩阵","",""),
            tool("verify_all","全面验证：路由+VLAN+ping 矩阵，改前改后都先跑它",
                prop("src","string","源设备，可空")+","+prop("dst","string","目标，可空"),""),
            tool("list_interfaces","列接口状态/IP/模式/VLAN/对端（device 可空=全部）",
                prop("device","string","设备名，可空"),""),
            tool("list_commands","按角色列可用命令 role=router/switch/pc，mode=user/priv/config/if",
                prop("role","string","router/switch/pc")+","+prop("mode","string","模式，可空"),"\"role\""),
            tool("get_ospf_neighbors","OSPF 邻居表（device 可空=全部 OSPF 路由器）",
                prop("device","string","设备名，可空"),""),
            tool("get_services","服务器/DHCP 服务状态与地址池/绑定（device 可空=全部）",
                prop("device","string","设备名，可空"),""),
            tool("get_change_log","AI 工具变更日志（ok/applied）","",""),
            tool("sim_run","模拟运行流量 proto=ICMP/TCP/UDP，可带 port/count",
                prop("src","string","源设备")+","+prop("dst","string","目标设备或 IP")+","
                +prop("proto","string","协议，可空")+","+prop("port","number","端口，可空")+","
                +prop("count","number","次数，可空"),
                "\"src\",\"dst\""),
            tool("check_goal","检查目标 kind=ping/route/vlan/lab（默认实验目标）",
                prop("kind","string","目标类型，可空")+","+prop("src","string","源，可空")+","
                +prop("dst","string","目标，可空")+","+prop("device","string","设备，可空")+","
                +prop("prefix","string","路由前缀，可空")+","+prop("lab","string","实验，可空"),""),
            tool("get_routing_table","路由表，可 filter=static/rip/ospf/eigrp/connected 或前缀 IP",
                prop("device","string","设备名")+","+prop("filter","string","过滤，可空"),
                "\"device\""),
        };
        boolean first=true;
        for(int i=0;i<ts.length;i++){
            if(disabled!=null&&disabled.contains(ALL_TOOLS[i]))continue;
            if(!first)b.append(",");first=false;b.append(ts[i]);}
        return b.append("]").toString();
    }
    // permission category: read (auto) / config / topology / file
    static String category(String name){
        if(name.equals("get_topology")||name.equals("get_device_config")
            ||name.equals("ping_test")||name.equals("traceroute_test")
            ||name.equals("check_lab")||name.equals("list_labs")
            ||name.equals("quiz_state")||name.equals("list_projects")
            ||name.equals("get_settings")||name.equals("subnet_calc")
            ||name.equals("fit_view")||name.equals("sim_step")
            ||name.equals("screenshot_topology")||name.equals("select_device")
            ||name.equals("web_search")||name.equals("snapshot_list")
            ||name.equals("get_config_diff")||name.equals("verify_routing")
            ||name.equals("verify_vlan")||name.equals("ping_matrix")
            ||name.equals("verify_all")||name.equals("list_interfaces")
            ||name.equals("list_commands")||name.equals("get_ospf_neighbors")
            ||name.equals("get_services")||name.equals("get_change_log")
            ||name.equals("sim_run")||name.equals("check_goal")
            ||name.equals("get_routing_table")
            )return "read";
        if(name.equals("snapshot_create")||name.equals("snapshot_restore")
            )return "config";
        if(name.equals("run_cli")||name.equals("set_pc_ip")
            ||name.equals("set_interface")||name.equals("pc_cmd")
            ||name.equals("set_pc_dhcp")||name.equals("server_service"))return "config";
        if(name.equals("save_project")||name.equals("save_project_as")
            ||name.equals("export_project")||name.equals("import_project")
            ||name.equals("delete_project")||name.equals("open_project"))return "file";
        if(name.equals("set_setting"))return "settings";
        if(name.equals("open_lab")||name.equals("reset_lab"))return "lab";
        if(name.equals("send_pdu"))return "sim";
        return "topology";
    }
    static String categoryLabel(String c){
        if(c.equals("read"))return "读取状态";
        if(c.equals("config"))return "修改配置";
        if(c.equals("file"))return "项目文件";
        if(c.equals("settings"))return "应用设置";
        if(c.equals("lab"))return "打开/重置实验";
        if(c.equals("sim"))return "发送模拟报文";
        return "修改拓扑";
    }
    static String toolLabel(String name){
        if(name.equals("get_topology"))return "读取拓扑";
        if(name.equals("get_device_config"))return "读取设备配置";
        if(name.equals("run_cli"))return "执行 CLI 命令";
        if(name.equals("ping_test"))return "Ping 测试";
        if(name.equals("traceroute_test"))return "Traceroute 测试";
        if(name.equals("check_lab"))return "检查实验";
        if(name.equals("add_device"))return "添加设备";
        if(name.equals("remove_device"))return "删除设备";
        if(name.equals("add_link"))return "添加连线";
        if(name.equals("remove_link"))return "删除连线";
        if(name.equals("set_pc_ip"))return "设置 IP";
        if(name.equals("save_project"))return "保存项目";
        if(name.equals("move_device"))return "移动设备";
        if(name.equals("rename_device"))return "重命名设备";
        if(name.equals("copy_device"))return "复制设备";
        if(name.equals("add_note"))return "添加注释";
        if(name.equals("remove_note"))return "删除注释";
        if(name.equals("clear_canvas"))return "清空画布";
        if(name.equals("fit_view"))return "适配视图";
        if(name.equals("set_interface"))return "设置接口";
        if(name.equals("pc_cmd"))return "PC 命令";
        if(name.equals("set_pc_dhcp"))return "DHCP 获取地址";
        if(name.equals("server_service"))return "服务器服务";
        if(name.equals("send_pdu"))return "发送 PDU";
        if(name.equals("sim_step"))return "模拟单步";
        if(name.equals("list_labs"))return "实验列表";
        if(name.equals("open_lab"))return "打开实验";
        if(name.equals("reset_lab"))return "重置实验";
        if(name.equals("quiz_state"))return "自测状态";
        if(name.equals("list_projects"))return "项目列表";
        if(name.equals("open_project"))return "打开项目";
        if(name.equals("save_project_as"))return "另存项目";
        if(name.equals("export_project"))return "导出项目";
        if(name.equals("import_project"))return "导入项目";
        if(name.equals("delete_project"))return "删除项目";
        if(name.equals("get_settings"))return "读取设置";
        if(name.equals("set_setting"))return "修改设置";
        if(name.equals("subnet_calc"))return "子网计算";
        if(name.equals("build_topology"))return "搭建拓扑";
        if(name.equals("auto_layout"))return "自动排版";
        if(name.equals("select_device"))return "选中设备";
        if(name.equals("open_device_page"))return "打开设备页";
        if(name.equals("undo"))return "撤销操作";
        if(name.equals("redo"))return "重做操作";
        if(name.equals("screenshot_topology"))return "拓扑快照";
        if(name.equals("web_search"))return "联网搜索";
        if(name.equals("snapshot_create"))return "创建快照";
        if(name.equals("snapshot_list"))return "快照列表";
        if(name.equals("snapshot_restore"))return "恢复快照";
        if(name.equals("get_config_diff"))return "配置差异";
        if(name.equals("verify_routing"))return "验证路由";
        if(name.equals("verify_vlan"))return "验证 VLAN";
        if(name.equals("ping_matrix"))return "Ping 矩阵";
        if(name.equals("verify_all"))return "全面验证";
        if(name.equals("list_interfaces"))return "接口列表";
        if(name.equals("list_commands"))return "命令列表";
        if(name.equals("get_ospf_neighbors"))return "OSPF 邻居";
        if(name.equals("get_services"))return "服务状态";
        if(name.equals("get_change_log"))return "变更日志";
        if(name.equals("sim_run"))return "模拟运行";
        if(name.equals("check_goal"))return "检查目标";
        if(name.equals("get_routing_table"))return "路由表";
        if(name.startsWith("ext_"))return "外部 MCP 工具";
        return name;
    }

    static String buildRequest(Provider p,String system,ArrayList<Msg> msgs,
                               String toolsJsonOrNull){return buildRequest(p,system,msgs,toolsJsonOrNull,"");}
    static String buildRequest(Provider p,String system,ArrayList<Msg> msgs,
                               String toolsJsonOrNull,String thinking){
        StringBuilder b=new StringBuilder();
        b.append("{\"model\":").append(Json.q(p.model))
         .append(",\"stream\":true,\"stream_options\":{\"include_usage\":true},\"messages\":[");
        b.append("{\"role\":\"system\",\"content\":").append(Json.q(system)).append("}");
        for(Msg m:msgs){
            if(m.role.equals("assistant")&&m.segments!=null&&!m.segments.isEmpty()){
                for(Seg g:segsSnapshot(m)){
                    if(g.kind.equals("tool")){
                        b.append(",{\"role\":\"tool\",\"tool_call_id\":").append(Json.q(g.toolId))
                         .append(",\"content\":").append(Json.q(g.content)).append("}");
                    }else if(g.kind.equals("nudge")){
                        b.append(",{\"role\":\"user\",\"content\":")
                         .append(Json.q(g.content)).append("}");
                    }else if(g.toolCallsJson.length()>0){
                        b.append(",{\"role\":\"assistant\",\"content\":")
                         .append(g.content.length()>0?Json.q(g.content):"null")
                         .append(",\"tool_calls\":").append(g.toolCallsJson).append("}");
                    }else if(g.content.length()>0){
                        b.append(",{\"role\":\"assistant\",\"content\":")
                         .append(Json.q(g.content)).append("}");
                    }
                }
            }else if(m.role.equals("tool")){
                b.append(",{\"role\":\"tool\",\"tool_call_id\":").append(Json.q(m.toolId))
                 .append(",\"content\":").append(Json.q(m.content)).append("}");
            }else if(m.role.equals("assistant")&&m.toolCallsJson.length()>0){
                b.append(",{\"role\":\"assistant\",\"content\":")
                 .append(m.content.length()>0?Json.q(m.content):"null")
                 .append(",\"tool_calls\":").append(m.toolCallsJson).append("}");
            }else if(m.role.equals("assistant")&&m.content.length()==0
                    &&m.toolCallsJson.length()==0){
                // in-progress empty turn: not sent on the wire
            }else if(m.role.equals("user")||m.role.equals("assistant")){
                String wire=m.content;
                if(m.role.equals("user")&&m.inject!=null&&m.inject.length()>0)
                    wire=wire+"\n"+m.inject;
                b.append(",{\"role\":").append(Json.q(m.role))
                 .append(",\"content\":").append(Json.q(wire)).append("}");
            }
        }
        b.append("]");
        if(toolsJsonOrNull!=null&&toolsJsonOrNull.length()>2)
            b.append(",\"tools\":").append(toolsJsonOrNull).append(",\"tool_choice\":\"auto\"");
        if(thinking!=null&&thinking.length()>0)
            b.append(",\"reasoning_effort\":").append(Json.q(thinking));
        try{if(p.temperature.trim().length()>0)b.append(",\"temperature\":").append(Double.parseDouble(p.temperature.trim()));}catch(Exception e){}
        try{if(p.maxTokens.trim().length()>0)b.append(",\"max_tokens\":").append(Integer.parseInt(p.maxTokens.trim()));}catch(Exception e){}
        // YuPy custom body: provider JSON object merged, protected keys skipped
        try{String cb=p.customBody==null?"":p.customBody.trim();
            if(cb.startsWith("{")&&cb.endsWith("}")){
                java.util.Map<String,Object> cm=Json.map(new Json.P(cb).val());
                for(java.util.Map.Entry<String,Object> e:cm.entrySet()){
                    String k=e.getKey();
                    if(k.equals("model")||k.equals("messages")||k.equals("input")
                        ||k.equals("stream")||k.equals("tools"))continue;
                    b.append(",").append(Json.q(k)).append(":")
                     .append(Json.write(e.getValue()));}}}catch(Exception e){}
        return b.append("}").toString();
    }
    static String toolCallsJson(ArrayList<ToolCall> calls){
        StringBuilder b=new StringBuilder("[");
        for(int i=0;i<calls.size();i++){ToolCall c=calls.get(i);
            if(i>0)b.append(",");
            b.append("{\"id\":").append(Json.q(c.id.length()>0?c.id:"call_"+i))
             .append(",\"type\":\"function\",\"function\":{\"name\":").append(Json.q(c.name))
             .append(",\"arguments\":").append(Json.q(c.args.length()>0?c.args:"{}"))
             .append("}}");}
        return b.append("]").toString();
    }
    // one SSE line -> delta text appended ("" if none); updates state
    static String parseSseLine(String line,StreamState st){
        if(line==null)return "";
        String s=line.trim();
        if(!s.startsWith("data:"))return "";
        s=s.substring(5).trim();
        if(s.equals("[DONE]")){st.sawDone=true;return "";}
        if(s.length()==0)return "";
        st.lines++;
        Object root;try{root=new Json.P(s).val();}catch(Exception e){return "";}
        Map<String,Object> m=Json.map(root);
        if(m.containsKey("error")){
            Object err=m.get("error");
            String em=err instanceof Map?Json.str(Json.map(err),"message"):String.valueOf(err);
            st.error=em.length()>0?em:"接口返回错误";return "";
        }
        parseUsage(Json.map(m.get("usage")),st);
        List<Object> choices=Json.list(m.get("choices"));
        if(choices.isEmpty())return "";
        Map<String,Object> ch=Json.map(choices.get(0));
        String fr=Json.str(ch,"finish_reason");
        if(fr.length()>0)st.finish=fr;
        Map<String,Object> delta=Json.map(ch.get("delta"));
        if(delta.isEmpty())delta=Json.map(ch.get("message"));
        String text=Json.str(delta,"content");
        if(text.length()>0){st.content.append(text);
            if(st.thinkStart>0&&st.thinkEnd==0)
                st.thinkEnd=System.currentTimeMillis();}
        String rc=Json.str(delta,"reasoning_content");
        if(rc.length()==0)rc=Json.str(delta,"reasoning");
        if(rc.length()>0){st.thinking.append(rc);
            if(st.thinkStart==0)st.thinkStart=System.currentTimeMillis();}
        if(!Json.list(delta.get("tool_calls")).isEmpty()
            &&st.thinkStart>0&&st.thinkEnd==0)
            st.thinkEnd=System.currentTimeMillis();
        for(Object o:Json.list(delta.get("tool_calls"))){
            Map<String,Object> tc=Json.map(o);
            int idx=Json.num(tc,"index",st.calls.size());if(idx<0||idx>31)idx=st.calls.size();
            ToolCall c=st.calls.get(idx);
            if(c==null){c=new ToolCall();st.calls.put(idx,c);}
            String id=Json.str(tc,"id");if(id.length()>0)c.id=id;
            Map<String,Object> fn=Json.map(tc.get("function"));
            String nm=Json.str(fn,"name");if(nm.length()>0)c.name+=nm;
            String ar=Json.str(fn,"arguments");if(ar.length()>0)c.args+=ar;
        }
        return text;
    }
    // ---- loop robustness: unlimited rounds/retries/nudges (Yue: 无限轮数).
    // Only the user stop button, a finished reply, or the identical-call
    // loop guard below may end a run; there is no numeric cap anywhere.
    static final String TOOL_ROUNDS_LABEL="无限";
    // verdicts
    static final int V_TOOLS=1,V_DONE=2,V_EMPTY=3,V_LENGTH=4,V_TRUNCATED=5,V_ERROR=6;
    static int verdict(StreamState st){
        if(st.error.length()>0)return V_ERROR;
        boolean hasCalls=false;
        for(ToolCall c:st.calls.values())if(c.name.length()>0)hasCalls=true;
        boolean complete=st.sawDone||st.finish.length()>0;
        if(!complete)return V_TRUNCATED; // stream cut: partial anything
        if(hasCalls)return V_TOOLS;
        if(st.finish.equals("length"))return V_LENGTH;
        if(st.content.toString().trim().length()==0)return V_EMPTY;
        return V_DONE;
    }
    // actions
    static final int A_TOOLS=1,A_FINISH=2,A_RETRY=3,A_NUDGE=4,A_INTERRUPT=5;
    static int nextAction(int verdict){
        switch(verdict){
            case V_TOOLS:return A_TOOLS;
            case V_DONE:return A_FINISH;
            case V_LENGTH:return A_NUDGE; // unlimited length-continue
            case V_EMPTY:case V_TRUNCATED:case V_ERROR:
                return A_RETRY; // unlimited retry, caller backs off
            default:return A_INTERRUPT;
        }
    }
    // retry backoff: 1s,2s,4s,8s then 15s flat, forever until stop/success
    static long backoffMs(int attempt){
        if(attempt<=0)return 1000L;
        if(attempt==1)return 2000L;
        if(attempt==2)return 4000L;
        if(attempt==3)return 8000L;
        return 15000L;
    }
    // identical repeated tool-call guard: same name+args round after round
    // means the model is spinning; pause (with 继续 button) instead of
    // silently capping. Any different round resets the streak.
    static String toolSignature(java.util.Collection<ToolCall> calls){
        java.util.ArrayList<String> parts=new java.util.ArrayList<String>();
        for(ToolCall c:calls)if(c.name.length()>0)
            parts.add(c.name+"("+(c.args==null?"":c.args.trim())+")");
        java.util.Collections.sort(parts);
        StringBuilder b=new StringBuilder();
        for(String x:parts){if(b.length()>0)b.append('|');b.append(x);}
        return b.toString();
    }
    static class LoopGuard{
        static final int PAUSE_AT=3;
        String last="";int streak=0;
        // returns true when this round is the PAUSE_AT-th identical round
        boolean observe(String sig){
            if(sig.length()>0&&sig.equals(last))streak++;
            else{last=sig;streak=sig.length()>0?1:0;}
            return streak>=PAUSE_AT;
        }
    }
    // non-streaming fallback body -> fill state
    static void parseChatBody(String body,StreamState st){
        Object root=new Json.P(body).val();
        Map<String,Object> m=Json.map(root);
        if(m.containsKey("error")){
            Object err=m.get("error");
            String em=err instanceof Map?Json.str(Json.map(err),"message"):String.valueOf(err);
            throw new RuntimeException(em.length()>0?em:"接口返回错误");
        }
        parseUsage(Json.map(m.get("usage")),st);
        List<Object> choices=Json.list(m.get("choices"));
        if(choices.isEmpty())throw new RuntimeException("接口没有返回内容");
        Map<String,Object> msg=Json.map(Json.map(choices.get(0)).get("message"));
        st.sawDone=true;st.finish="stop";
        st.content.append(Json.str(msg,"content"));
        st.thinking.append(Json.str(msg,"reasoning_content"));
        int i=0;
        for(Object o:Json.list(msg.get("tool_calls"))){
            Map<String,Object> tc=Json.map(o);ToolCall c=new ToolCall();
            c.id=Json.str(tc,"id");
            Map<String,Object> fn=Json.map(tc.get("function"));
            c.name=Json.str(fn,"name");c.args=Json.str(fn,"arguments");
            st.calls.put(i++,c);
        }
    }
    // legacy bubbles had injection appended; strip for display/export
    static String displayContent(Msg m){
        String c=m.content==null?"":m.content;
        if(m.role.equals("user")){
            c=c.replaceAll("(?s)\\n\\[(Skills|世界书|模式注入)[^\\]]*\\][^\\n]*(\\n\\[[^\\]]*\\][^\\n]*)*\\s*$","");
            c=c.replaceAll("(?s)\\n\\[联网搜索已开启[^\\]]*\\]\\s*$","");
            c=c.replaceAll("(?s)\\n\\[附件：[^\\]]*\\]\\s*$","");
        }
        return c.trim();
    }
    static ArrayList<String> parseModels(String body){
        ArrayList<String> out=new ArrayList<String>();
        Object root=new Json.P(body).val();
        for(Object o:Json.list(Json.map(root).get("data"))){
            String id=Json.str(Json.map(o),"id");
            if(id.length()>0&&!out.contains(id))out.add(id);
        }
        Collections.sort(out);
        return out;
    }
    // null = arguments JSON damaged: caller must refuse to run the
    // tool instead of silently treating it as no-args (a no-arg
    // destructive tool like clear_canvas would otherwise execute)
    static Map<String,Object> parseArgs(String argsJson){
        try{Json.P pp=new Json.P(argsJson==null||argsJson.trim().length()==0?"{}":argsJson);
            pp.strict=true;Object o=pp.val();
            return o instanceof Map?Json.map(o):null;}
        catch(Exception e){return null;}
    }
    static String arg(Map<String,Object> a,String k){
        Object o=a.get(k);return o==null?"":o.toString().trim();
    }

    // ---- context summaries for the model ----
    static String typeCn(DevType t){
        switch(t){case ROUTER:return "路由器";case SWITCH:return "交换机";
            case PC:return "PC";case LAPTOP:return "笔记本";case SERVER:return "服务器";
            case HUB:return "集线器";case ASA:return "ASA防火墙";
            case CLOUD:return "云(WAN)";case AP:return "无线AP";
            default:return "无线路由";}
    }
    static String topologySummary(Project p){
        Engine e=new Engine(p);
        StringBuilder b=new StringBuilder();
        b.append("项目「").append(p.name).append("」设备 ").append(p.devices.size())
         .append(" 台，连线 ").append(p.links.size()).append(" 条\n");
        for(Device d:p.devices){
            b.append("- ").append(d.name).append("（").append(typeCn(d.type))
             .append(" ").append(d.model()).append("）");
            ArrayList<String> ips=new ArrayList<String>();
            for(Iface f:d.ifaces)if(f.hasIp()){Engine.IfaceState st=e.ifaceState(d,f);
                ips.add(f.name+"="+f.ip+"/"+Ip.prefixLen(f.mask)
                    +(st.effectiveUp?"":"(down:"+st.reason+")"));}
            if(!ips.isEmpty())b.append(" ").append(join(ips,", "));
            if(d.isEnd()&&d.gateway.length()>0)b.append(" 网关=").append(d.gateway);
            if(d.ripOn)b.append(" RIP开");
            if(d.ospfOn)b.append(" OSPF开");
            b.append("\n");
        }
        for(Link l:p.links){
            Device a=p.dev(l.aDev),c=p.dev(l.bDev);
            if(a==null||c==null)continue;
            b.append("连线 ").append(a.name).append(" ").append(l.aIf)
             .append(" <-> ").append(c.name).append(" ").append(l.bIf)
             .append("（").append(l.cable).append(e.linkUp(l)?"，通":"，不通").append("）\n");
        }
        return b.toString();
    }
    static String deviceConfig(Project p,Device d){
        StringBuilder b=new StringBuilder();
        b.append(d.name).append("（").append(typeCn(d.type)).append(" ").append(d.model()).append("）\n");
        Engine eng0=new Engine(p);
        for(Iface f:d.ifaces){
            Engine.IfaceState st=eng0.ifaceState(d,f);
            b.append(f.name).append(" ").append(st.text());
            if(f.hasIp()){b.append(" ").append(f.ip).append(" ").append(f.mask);
                if(f.ip.startsWith("169.254."))b.append("（APIPA 自动专用地址，DHCP 失败，非手动/DHCP 成功地址）");}
            if(f.dot1q>0)b.append(" dot1Q ").append(f.dot1q);
            if(f.natRole.length()>0)b.append(" nat ").append(f.natRole);
            if(f.aclIn.length()>0)b.append(" acl-in ").append(f.aclIn);
            if(f.aclOut.length()>0)b.append(" acl-out ").append(f.aclOut);
            if(f.helperAddress.length()>0)b.append(" helper=").append(f.helperAddress);
            if(f.standbyIp.length()>0)b.append(" standby").append(f.standbyGroup)
                .append("=").append(f.standbyIp);
            b.append("\n");
        }
        if(d.isEnd())b.append("网关=").append(d.gateway).append(" DNS=").append(d.dns)
            .append(" 模式=").append(d.pcMode).append("\n");
        if(!d.vlans.isEmpty())b.append("VLAN: ").append(d.vlans.keySet()).append("\n");
        for(RouteCfg r:d.staticRoutes){
            Engine.StaticState st=eng0.staticRouteState(d,r);
            String exit=st.exit.length()>0?st.exit:"（出口未定）";
            b.append("静态路由 ").append(r.net).append(" ").append(r.mask)
             .append(r.nextHop.length()>0?" via "+r.nextHop:"")
             .append(" 出口 ").append(exit)
             .append(st.installed?" 已装表":" inactive（未装表："+st.detail+"）")
             .append("\n");}
        if(d.ripOn)b.append("RIP v").append(d.ripVersion).append(" network ").append(d.ripNets).append("\n");
        if(d.ospfOn){b.append("OSPF ").append(d.ospfPid).append(":");
            for(OspfNet o:d.ospfNets)b.append(" ").append(o.net).append(" area ").append(o.area);
            b.append("\n");}
        if(!d.acls.isEmpty())b.append("ACL: ").append(d.acls.keySet()).append("\n");
        if(!d.dhcpPools.isEmpty()){b.append("DHCP池:\n");
            for(DhcpPool pool:d.dhcpPools.values())
                b.append(" ").append(pool.name).append(" ").append(pool.net)
                 .append(" ").append(pool.mask).append(" 网关=").append(pool.gateway)
                 .append(" DNS=").append(pool.dns).append("\n");}
        if(d.eigrpOn)b.append("EIGRP AS ").append(d.eigrpAs).append(" network ")
            .append(d.eigrpNets.size()).append(" 条\n");
        if(d.type==DevType.SERVER){
            b.append("服务器服务: Web=").append(d.httpOn?"开":"关")
             .append(" DNS=").append(d.dnsOn?"开":"关")
             .append(" DHCP=").append(d.dhcpServerOn?"开":"关")
             .append(" 邮件=").append(d.mailOn?"开":"关")
             .append(" FTP=").append(d.ftpOn?"开":"关")
             .append(" TFTP=").append(d.tftpOn?"开":"关")
             .append(" AAA=").append(d.aaaOn?"开":"关").append("\n");
            if(d.dhcpServerOn)b.append("DHCP地址池: ").append(d.dhcpStart)
                .append(" - ").append(d.dhcpEnd).append(" 掩码=").append(d.dhcpMask)
                .append(" 网关=").append(d.dhcpGateway).append(" DNS=").append(d.dhcpDns)
                .append("\n");
            if(!d.dnsRecords.isEmpty())b.append("DNS记录: ").append(d.dnsRecords).append("\n");
            if(!d.ftpFiles.isEmpty())b.append("FTP文件: ").append(d.ftpFiles.keySet()).append("\n");}
        if(!d.dhcpBindings.isEmpty())b.append("DHCP绑定: ").append(d.dhcpBindings).append("\n");
        Engine e=new Engine(p);
        if(d.isRouterLike()||d.type==DevType.SWITCH){
            b.append("路由表:\n");
            String[][] segs={{"C","直连 connected"},{"S","静态 static"},
                {"R","RIP"},{"O","OSPF"},{"D","EIGRP"}};
            ArrayList<RouteEntry> allRoutes=e.routes(d);
            for(String[] seg:segs){
                boolean head=false;
                for(RouteEntry r:allRoutes){
                    if(!r.code.equals(seg[0]))continue;
                    if(!head){b.append(" [").append(seg[1]).append("]\n");head=true;}
                    int ad=r.code.equals("S")?1:(r.code.equals("R")?120
                        :(r.code.equals("D")?90:(r.code.equals("O")?110:0)));
                    b.append(" ").append(r.code).append(" ")
                     .append(r.net).append("/").append(Ip.prefixLen(r.mask))
                     .append(" [").append(ad).append("/")
                     .append(r.code.equals("S")||r.code.equals("C")?0:r.metric).append("]")
                     .append(r.nextHop.length()>0?" via "+r.nextHop:"")
                     .append(" ").append(r.iface).append("\n");}}
        }
        return b.toString();
    }
    static String join(List<String> l,String sep){
        StringBuilder b=new StringBuilder();
        for(String s:l){if(b.length()>0)b.append(sep);b.append(s);}
        return b.toString();
    }
    static ArrayList<String> codeBlocks(String text){
        ArrayList<String> out=new ArrayList<String>();
        if(text==null)return out;
        String[] parts=text.split("```");
        for(int i=1;i<parts.length;i+=2){
            String blk=parts[i];
            int nl=blk.indexOf('\n');
            if(nl>=0&&blk.substring(0,nl).trim().matches("[A-Za-z0-9_-]*"))
                blk=blk.substring(nl+1);
            blk=blk.trim();
            if(blk.length()>0)out.add(blk);
        }
        return out;
    }

    // ---- persistence (JSON strings for SharedPreferences) ----
    static String providersToJson(ArrayList<Provider> list){
        StringBuilder b=new StringBuilder("[");
        for(int i=0;i<list.size();i++){Provider p=list.get(i);
            if(i>0)b.append(",");
            b.append("{\"id\":").append(Json.q(p.id)).append(",\"name\":").append(Json.q(p.name))
             .append(",\"baseUrl\":").append(Json.q(p.baseUrl))
             .append(",\"apiKey\":").append(Json.q(p.apiKey))
             .append(",\"model\":").append(Json.q(p.model)).append(",\"enabled\":").append(p.enabled)
             .append(",\"temperature\":").append(Json.q(p.temperature))
             .append(",\"maxTokens\":").append(Json.q(p.maxTokens))
             .append(",\"protocol\":").append(Json.q(p.protocol))
             .append(",\"proxy\":").append(Json.q(p.proxy))
             .append(",\"customBody\":").append(Json.q(p.customBody))
             .append(",\"chatPath\":").append(Json.q(p.chatPath))
             .append(",\"extraHeaders\":").append(Json.q(p.extraHeaders))
             .append(",\"responseApi\":").append(p.responseApi)
             .append(",\"passReasoning\":").append(p.passReasoning)
             .append(",\"showBalance\":").append(p.showBalance)
             .append(",\"contextLength\":")
             .append(migrateContextLength(p.contextLength))
             .append(",\"modelNames\":{");
            boolean firstMn=true;
            for(java.util.Map.Entry<String,String> e:p.modelNames.entrySet()){
                if(!firstMn)b.append(",");firstMn=false;
                b.append(Json.q(e.getKey())).append(":")
                 .append(Json.q(e.getValue()));}
            b.append("},\"modelCtx\":{");
            boolean firstMc=true;
            for(java.util.Map.Entry<String,Integer> e:p.modelCtx.entrySet()){
                if(!firstMc)b.append(",");firstMc=false;
                b.append(Json.q(e.getKey())).append(":")
                 .append(migrateContextLength(e.getValue()));}
            b.append("},\"fav\":[");
            for(int j=0;j<p.favModels.size();j++){if(j>0)b.append(",");b.append(Json.q(p.favModels.get(j)));}
            b.append("],\"models\":[");
            for(int j=0;j<p.models.size();j++){if(j>0)b.append(",");b.append(Json.q(p.models.get(j)));}
            b.append("]}");}
        return b.append("]").toString();
    }
    static ArrayList<Provider> providersFromJson(String s){
        ArrayList<Provider> out=new ArrayList<Provider>();
        if(s==null||s.trim().length()==0)return out;
        try{for(Object o:Json.list(new Json.P(s).val())){
            Map<String,Object> m=Json.map(o);Provider p=new Provider();
            p.id=Json.str(m,"id");p.name=Json.str(m,"name");p.baseUrl=Json.str(m,"baseUrl");
            p.apiKey=Json.str(m,"apiKey");p.model=Json.str(m,"model");
            p.enabled=Json.bool(m,"enabled",true);p.temperature=Json.str(m,"temperature");p.maxTokens=Json.str(m,"maxTokens");
            p.protocol=Json.str(m,"protocol");if(p.protocol.length()==0)p.protocol="openai";
            p.proxy=Json.str(m,"proxy");p.customBody=Json.str(m,"customBody");
            p.chatPath=Json.str(m,"chatPath");p.extraHeaders=Json.str(m,"extraHeaders");
            p.responseApi=Json.bool(m,"responseApi",false);
            p.passReasoning=Json.bool(m,"passReasoning",false);
            p.showBalance=Json.bool(m,"showBalance",false);
            p.contextLength=migrateContextLength(
                Json.num(m,"contextLength",0));
            for(java.util.Map.Entry<String,Object> e
                    :Json.map(m.get("modelNames")).entrySet())
                if(e.getValue()!=null)
                    p.modelNames.put(e.getKey(),AiExt.stripAvTags(e.getValue().toString()));
            for(java.util.Map.Entry<String,Object> e
                    :Json.map(m.get("modelCtx")).entrySet())
                if(e.getValue() instanceof Number)
                    p.modelCtx.put(e.getKey(),migrateContextLength(
                        ((Number)e.getValue()).intValue()));
            for(Object mo:Json.list(m.get("fav")))if(mo!=null&&!p.favModels.contains(mo.toString()))p.favModels.add(mo.toString());
            for(Object mo:Json.list(m.get("models")))if(mo!=null&&mo.toString().trim().length()>0&&!p.models.contains(mo.toString()))p.models.add(mo.toString());
            if(p.id.length()==0)p.id="p"+System.nanoTime()+out.size();
            out.add(p);}}catch(Exception e){}
        return out;
    }
    static String sessionsToJson(ArrayList<Session> list){
        StringBuilder b=new StringBuilder("[");
        for(int i=0;i<list.size();i++){Session s=list.get(i);
            if(i>0)b.append(",");
            b.append("{\"id\":").append(Json.q(s.id)).append(",\"title\":").append(Json.q(s.title))
             .append(",\"pinned\":").append(s.pinned).append(",\"msgs\":[");
            // v2.9.7: full history persisted, no 80-msg truncation
            // (chat file, atomic write); snapshot vs concurrent adds
            ArrayList<Msg> snap=snapshot(s);
            int from=0;
            for(int j=from;j<snap.size();j++){Msg m=snap.get(j);
                if(j>from)b.append(",");
                b.append("{\"role\":").append(Json.q(m.role))
                 .append(",\"content\":").append(Json.q(
                     m.role.equals("assistant")?turnText(m):m.content))
                 .append(",\"done\":").append(m.done)
                 .append(",\"segments\":[");
                java.util.ArrayList<Seg> sgs=m.segments==null
                    ?new java.util.ArrayList<Seg>():segsSnapshot(m);
                for(int k=0;k<sgs.size();k++){Seg g=sgs.get(k);
                    if(k>0)b.append(",");
                    b.append("{\"kind\":").append(Json.q(g.kind))
                     .append(",\"content\":").append(Json.q(g.content))
                     .append(",\"thinking\":").append(Json.q(g.thinking))
                     .append(",\"thinkMs\":").append(g.thinkMs)
                     .append(",\"toolCallsJson\":").append(Json.q(g.toolCallsJson))
                     .append(",\"toolId\":").append(Json.q(g.toolId))
                     .append(",\"toolName\":").append(Json.q(g.toolName))
                     .append(",\"toolArgs\":").append(Json.q(g.toolArgs))
                     .append("}");}
                b.append("]")
                 .append(",\"toolId\":").append(Json.q(m.toolId))
                 .append(",\"toolName\":").append(Json.q(m.toolName))
                 .append(",\"toolArgs\":").append(Json.q(m.toolArgs))
                 .append(",\"toolCallsJson\":").append(Json.q(m.toolCallsJson))
                 .append(",\"starred\":").append(m.starred)
                 .append(",\"thinking\":").append(Json.q(m.thinking==null?"":m.thinking))
                 .append(",\"thinkMs\":").append(m.thinkMs)
                 .append(",\"inject\":").append(Json.q(m.inject==null?"":m.inject))
                 .append(",\"tokIn\":").append(m.tokIn)
                 .append(",\"tokOut\":").append(m.tokOut)
                 .append(",\"tokEst\":").append(m.tokEst?1:0)
                 .append(",\"tokSteps\":").append(m.tokSteps)
                 .append(",\"tokCtx\":").append(m.tokCtx)
                 .append(",\"tokCached\":").append(m.tokCached)
                 .append(",\"tokGenMs\":").append(m.tokGenMs)
                 .append(",\"ts\":").append(m.ts).append("}");}
            b.append("]}");}
        return b.append("]").toString();
    }
    static ArrayList<Session> sessionsFromJson(String s){
        ArrayList<Session> out=new ArrayList<Session>();
        if(s==null||s.trim().length()==0)return out;
        try{for(Object o:Json.list(new Json.P(s).val())){
            Map<String,Object> m=Json.map(o);Session ss=new Session();
            ss.id=Json.str(m,"id");ss.title=Json.str(m,"title");
            ss.pinned=Json.bool(m,"pinned",false);
            for(Object mo:Json.list(m.get("msgs"))){
                Map<String,Object> mm=Json.map(mo);Msg msg=new Msg();
                msg.role=Json.str(mm,"role");msg.content=Json.str(mm,"content");
                msg.toolId=Json.str(mm,"toolId");msg.toolName=Json.str(mm,"toolName");
                msg.toolArgs=Json.str(mm,"toolArgs");msg.toolCallsJson=Json.str(mm,"toolCallsJson");msg.starred=Json.bool(mm,"starred",false);
                msg.inject=Json.str(mm,"inject");
                msg.tokIn=Json.num(mm,"tokIn",0);msg.tokOut=Json.num(mm,"tokOut",0);
                msg.tokEst=Json.num(mm,"tokEst",0)>0;
                msg.tokSteps=Json.num(mm,"tokSteps",0);
                msg.tokCtx=Json.num(mm,"tokCtx",0);
                msg.tokCached=Json.num(mm,"tokCached",0);
                Object gm=mm.get("tokGenMs");
                if(gm instanceof Number)msg.tokGenMs=((Number)gm).longValue();
                msg.thinking=Json.str(mm,"thinking");
                Object tmv=mm.get("thinkMs");
                if(tmv instanceof Number)msg.thinkMs=((Number)tmv).longValue();
                Object tsv=mm.get("ts");if(tsv instanceof Number)msg.ts=((Number)tsv).longValue();
                msg.done=Json.bool(mm,"done",true);
                for(Object so:Json.list(mm.get("segments"))){
                    Map<String,Object> sm=Json.map(so);Seg g=new Seg();
                    g.kind=Json.str(sm,"kind");g.content=Json.str(sm,"content");
                    g.thinking=Json.str(sm,"thinking");
                    Object gv=sm.get("thinkMs");
                    if(gv instanceof Number)g.thinkMs=((Number)gv).longValue();
                    g.toolCallsJson=Json.str(sm,"toolCallsJson");
                    g.toolId=Json.str(sm,"toolId");g.toolName=Json.str(sm,"toolName");
                    g.toolArgs=Json.str(sm,"toolArgs");
                    if(g.kind.length()==0)g.kind="assistant";
                    msg.segments.add(g);}
                if(msg.role.equals("user"))msg.content=displayContent(msg);
                ss.msgs.add(msg);}
            mergeTurns(ss);
            out.add(ss);}}catch(Exception e){}
        return out;
    }
}
