package com.yuez.yutracer;
import java.util.*;
// v2.4 YuPy-aligned AI extras (pure logic): extensions, assistants,
// favourites, thinking depth, context compression, usage, export.
class AiExt {
    static class Ext { // 快捷消息/模式注入/世界书/Skills
        String id="",kind="quick",name="",content="",keywords="";
        boolean enabled=true;
        Ext(){} Ext(String k,String n,String c){kind=k;name=n;content=c;id="e"+System.nanoTime();}
    }
    static class Assistant {
        String id="",name="",prompt="",model="";
        Assistant(){} Assistant(String n,String p){name=n;prompt=p;id="a"+System.nanoTime();}
    }
    static final String[] EXT_KINDS={"quick","mode","world","skill"};
    static final String[] EXT_LABELS={"快捷消息","模式注入","世界书","Skills"};
    static String extLabel(String k){for(int i=0;i<EXT_KINDS.length;i++)if(EXT_KINDS[i].equals(k))return EXT_LABELS[i];return k;}
    static ArrayList<Ext> defaultExts(){
        ArrayList<Ext> l=new ArrayList<Ext>();
        l.add(new Ext("quick","排查不通","帮我排查连通性：先读拓扑，逐段 ping 找断点，修复后复测。"));
        l.add(new Ext("quick","检查实验","用 check_lab 检查当前实验，没过的逐项修复并复测。"));
        l.add(new Ext("quick","讲解知识点","结合当前实验，用学生能懂的话讲解涉及的知识点。"));
        l.add(new Ext("skill","静态路由排障","排静态路由时：查每台 show ip route，去程回程都要有，下一跳必须是直连网段地址。"));
        l.add(new Ext("skill","VLAN排障","排 VLAN 时：查端口 access vlan、trunk allowed、单臂子接口封装与网关。"));
        return l;
    }
    // existing users keep their exts; add any missing presets by name
    // Client build: dev presets seeded by a dev install must not
    // survive an overwrite to client. Names matched by char codes
    // so no dev strings exist in the client dex at all.
    static String devMark(){return new String(new char[]{0x81ea,0x68c0});}
    static String[] devToolNames(){
        String u="_";
        return new String[]{"self"+u+"check","get"+u+"ui"+u+"state",
            "get"+u+"ui"+u+"tree","ui"+u+"audit","screenshot"+u+"page",
            "get"+u+"layout"+u+"tokens","list"+u+"pages",
            "navigate"+u+"page","set"+u+"ui"+u+"pref","fault"+u+"inject"};}
    static boolean purgeDevPresets(ArrayList<Ext> l){
        boolean changed=false;String mark=devMark();
        for(int i=l.size()-1;i>=0;i--){Ext e=l.get(i);
            boolean dev=e.name.contains(mark);
            if(!dev)for(String t:devToolNames())
                if(e.content.contains(t)){dev=true;break;}
            if(dev){l.remove(i);changed=true;}}
        return changed;}
    static boolean mergePresets(ArrayList<Ext> l){
        boolean changed=false;
 changed=purgeDevPresets(l);
        for(Ext preset:defaultExts()){
            boolean found=false;
            for(Ext e:l)if(e.name.equals(preset.name))found=true;
            if(!found){l.add(preset);changed=true;}}
        return changed;}
    static ArrayList<Assistant> defaultAssistants(){
        ArrayList<Assistant> l=new ArrayList<Assistant>();
        l.add(new Assistant("网络实验助手",""));
        l.add(new Assistant("讲解老师","多用类比和分步讲解，先问学生思路再给答案，不要直接代做全部配置。"));
        l.add(new Assistant("排障工程师","只做诊断与修复，回答极简：断点、修复命令、验证结果。"));
        return l;
    }
    // injection text for a user message (mode/world/skill enabled)
    static String injection(ArrayList<Ext> exts,String userText){
        StringBuilder b=new StringBuilder();
        for(Ext e:exts){
            if(!e.enabled||e.kind.equals("quick"))continue;
            boolean hit=true;
            if(e.kind.equals("world")&&e.keywords.trim().length()>0){
                hit=false;
                for(String k:e.keywords.split("[,，]"))
                    if(k.trim().length()>0&&userText.contains(k.trim()))hit=true;
            }
            if(hit)b.append("\n[").append(extLabel(e.kind)).append("·")
                .append(e.name).append("] ").append(e.content);
        }
        return b.toString();
    }
    static String thinkingEffort(String level){
        if("low".equals(level))return "low";
        if("high".equals(level))return "high";
        return "medium";
    }
    static String thinkingLabel(String level){
        return "思考·"+("low".equals(level)?"浅":"high".equals(level)?"深":"中");
    }
    // v2.7.3: context retention default = ALL (0). Old default 20 is
    // migrated to all once; a finite value only exists if user picks it.
    static final int KEEP_ALL=0;
    static int migrateKeep(int stored,boolean migrated){
        if(!migrated&&stored==20)return KEEP_ALL;
        return stored<0?KEEP_ALL:stored;}
    static String keepLabel(int keep){return keep<=0?"全部":keep+" 轮";}
    static String contextRow(int n,int keep,int in,int out){
        return contextRow(n,keep,in,out,false);}
    static String contextRow(int n,int keep,int in,int out,boolean est){
        // v2.7.5: context counted by turns （轮）, one turn = user + one
        // merged assistant reply (thinking/text/tools inside it)
        return "上下文 "+n+" 轮 · "+(keep<=0?"全部保留":"保留最近 "+keep+" 轮")
            +" · ↑"+in+" ↓"+out+" tokens"+(est?"（估算）":"");}
    // keep last N turns (0=all, no compression); a turn is never split,
    // its user message stays with the merged assistant reply
    static ArrayList<AiCore.Msg> compress(ArrayList<AiCore.Msg> msgs,int keep){
        if(keep<=0)return new ArrayList<AiCore.Msg>(msgs);
        ArrayList<Integer> userIdx=new ArrayList<Integer>();
        for(int i=0;i<msgs.size();i++)
            if(msgs.get(i).role.equals("user")&&!AiCore.isNudge(msgs.get(i)))
                userIdx.add(i);
        if(userIdx.size()<=keep)return new ArrayList<AiCore.Msg>(msgs);
        int from=userIdx.get(userIdx.size()-keep);
        return new ArrayList<AiCore.Msg>(msgs.subList(from,msgs.size()));
    }
    static int estTokens(String s){return s==null?0:(int)Math.ceil(s.length()/1.6);}
    // Token totals come from supplier usage (prompt/completion per
    // round, summed on the turn). Estimated rounds are flagged in
    // slot 3 so the UI can label them 估算 instead of passing off
    // estimates as real usage. User text is never added on top of
    // prompt_tokens (it is already inside it).
    static int[] usage(ArrayList<AiCore.Session> sessions){
        int in=0,out=0,tools=0,est=0;
        for(AiCore.Session s:sessions)for(AiCore.Msg m:s.msgs){
            if(m.role.equals("assistant")){
                in+=m.tokIn;out+=m.tokOut;if(m.tokEst)est=1;
                for(AiCore.Seg g:AiCore.segsSnapshot(m))
                    if(g.kind.equals("tool"))tools++;}
            else if(m.role.equals("tool"))tools++;
        }
        return new int[]{in,out,tools,est};
    }
    static String exportMarkdown(AiCore.Session s){
        StringBuilder b=new StringBuilder("# ").append(s.title).append("\n\n");
        for(AiCore.Msg m:s.msgs){
            if(m.role.equals("user"))b.append("## 我\n\n").append(m.content).append("\n\n");
            else if(m.role.equals("assistant")){
                // one turn = one AI section, tools inline in order
                b.append("## AI\n\n");
                if(m.segments==null||m.segments.isEmpty()){
                    if(m.content.trim().length()>0)b.append(m.content).append("\n\n");
                }else for(AiCore.Seg g:AiCore.segsSnapshot(m)){
                    if(g.kind.equals("tool"))
                        b.append("> 工具 ").append(AiCore.toolLabel(g.toolName))
                         .append("：").append(g.content.replace("\n"," ")).append("\n\n");
                    else if(g.kind.equals("assistant")&&g.content.trim().length()>0)
                        b.append(g.content).append("\n\n");}}
            else if(m.role.equals("tool"))
                b.append("> 工具 ").append(AiCore.toolLabel(m.toolName))
                 .append("：").append(m.content.replace("\n"," ")).append("\n\n");
        }
        return b.toString();
    }
    static String autoTitle(String text){
        String t=text==null?"":text.trim().replaceAll("\\s+"," ");
        if(t.length()==0)return "新对话";
        return t.length()>18?t.substring(0,18)+"…":t;
    }
    // v3.0.1: ONE modality judgement for the whole app.
    // Tags: 对话/视觉/推理/代码/工具 only; audio/video removed.
    // Vision wire is NOT actually sent yet, so the tag says so.
    static ArrayList<String> modalityTags(String model){
        String m=(model==null?"":model).toLowerCase();
        ArrayList<String> t=new ArrayList<String>();
        t.add("对话");
        if(m.contains("vision")||m.contains("-vl")||m.contains("vl-")
            ||m.contains("4o")||m.contains("gemini"))t.add("视觉·未真发送");
        if(m.contains("reason")||m.contains("r1")||m.contains("o1")
            ||m.contains("o3")||m.contains("thinking")
            ||m.contains("deepseek-v4"))t.add("推理");
        if(m.contains("coder")||m.contains("code"))t.add("代码");
        t.add("工具");
        return t;
    }
    static String capabilityTags(String model){
        return AiCore.join(modalityTags(model)," · ");
    }
    // strip legacy audio/video modality words from stored text
    static String stripAvTags(String s){
        if(s==null)return "";
        return s.replaceAll("(?i)音频|视频|audio|video","")
            .replaceAll("[ ·,，/]+$","").replaceAll("^[ ·,，/]+","")
            .replaceAll("([ ·,，/])\1+","$1").trim();
    }
    // v3.0.1 same-name highlight: all occurrence ranges of token
    static ArrayList<int[]> highlightRanges(String text,String token){
        ArrayList<int[]> out=new ArrayList<int[]>();
        if(text==null||token==null||token.length()==0)return out;
        int i=0;while((i=text.indexOf(token,i))>=0){
            out.add(new int[]{i,i+token.length()});i+=token.length();}
        return out;
    }
    // word (device/interface/IP/command) around an offset
    static String tokenAt(String text,int off){
        if(text==null||off<0||off>=text.length())return "";
        java.util.regex.Matcher mt=java.util.regex.Pattern.compile(
            "[A-Za-z0-9_./-]+").matcher(text);
        while(mt.find())if(off>=mt.start()&&off<mt.end())return mt.group();
        return "";
    }
    // ---- JSON round-trip (tab-safe via Json.q) ----
    static String extsToJson(ArrayList<Ext> l){
        StringBuilder b=new StringBuilder("[");
        for(int i=0;i<l.size();i++){Ext e=l.get(i);if(i>0)b.append(",");
            b.append("{\"id\":").append(Json.q(e.id)).append(",\"kind\":").append(Json.q(e.kind))
             .append(",\"name\":").append(Json.q(e.name)).append(",\"content\":").append(Json.q(e.content))
             .append(",\"kw\":").append(Json.q(e.keywords)).append(",\"en\":").append(e.enabled).append("}");}
        return b.append("]").toString();
    }
    static ArrayList<Ext> extsFromJson(String s){
        ArrayList<Ext> l=new ArrayList<Ext>();
        Object o=null;try{o=new Json.P(s==null||s.length()==0?"[]":s).val();}catch(Exception e){}
        if(o instanceof List)for(Object it:(List<?>)o)if(it instanceof Map){
            Map<?,?> m=(Map<?,?>)it;Ext e=new Ext();
            e.id=str(m,"id");e.kind=str(m,"kind");e.name=str(m,"name");
            e.content=str(m,"content");e.keywords=str(m,"kw");
            e.enabled=!Boolean.FALSE.equals(m.get("en"));l.add(e);}
        return l;
    }
    static String assistantsToJson(ArrayList<Assistant> l){
        StringBuilder b=new StringBuilder("[");
        for(int i=0;i<l.size();i++){Assistant a=l.get(i);if(i>0)b.append(",");
            b.append("{\"id\":").append(Json.q(a.id)).append(",\"name\":").append(Json.q(a.name))
             .append(",\"prompt\":").append(Json.q(a.prompt)).append(",\"model\":").append(Json.q(a.model)).append("}");}
        return b.append("]").toString();
    }
    static ArrayList<Assistant> assistantsFromJson(String s){
        ArrayList<Assistant> l=new ArrayList<Assistant>();
        Object o=null;try{o=new Json.P(s==null||s.length()==0?"[]":s).val();}catch(Exception e){}
        if(o instanceof List)for(Object it:(List<?>)o)if(it instanceof Map){
            Map<?,?> m=(Map<?,?>)it;Assistant a=new Assistant();
            a.id=str(m,"id");a.name=str(m,"name");a.prompt=str(m,"prompt");a.model=str(m,"model");l.add(a);}
        return l;
    }
    // Bing HTML -> top results text (web_search tool)
    static String parseBing(String html,String q){
        if(html==null||html.length()==0)return "错误：搜索无返回";
        StringBuilder out=new StringBuilder("联网搜索「"+q+"」结果：\n");
        java.util.regex.Matcher m=java.util.regex.Pattern.compile(
            "<li class=\"b_algo\"[\\s\\S]*?<h2[^>]*><a[^>]*href=\"([^\"]+)\"[^>]*>([\\s\\S]*?)</a>[\\s\\S]*?<p[^>]*>([\\s\\S]*?)</p>")
            .matcher(html);
        int n=0;
        while(m.find()&&n<5){n++;
            out.append(n).append(". ").append(stripTags(m.group(2))).append("\n")
               .append(stripTags(m.group(3))).append("\n")
               .append(m.group(1)).append("\n");}
        if(n==0)return "联网搜索「"+q+"」没有解析到结果（页面结构变化或被拦截）。";
        return out.toString().trim();
    }
    static String stripTags(String h){
        return h.replaceAll("<[^>]+>","").replace("&amp;","&")
            .replace("&quot;","\"").replace("&#39;","'")
            .replace("&lt;","<").replace("&gt;",">").replace("&nbsp;"," ")
            .replaceAll("\\s+"," ").trim();
    }
    static String str(Map<?,?> m,String k){Object v=m.get(k);return v==null?"":String.valueOf(v);}
}
