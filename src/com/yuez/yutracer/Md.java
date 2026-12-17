package com.yuez.yutracer;
import java.util.*;
import java.util.regex.*;

// v2.7 streaming-safe markdown: pure logic, JVM-testable.
// Partial input (unclosed fence, half table row) parses to stable blocks
// so the live view only replaces the changed tail, never flickers.
class Md {
    static class Block {
        String type="p"; // p h code table list quote hr
        int level=0; String text=""; String lang=""; boolean closed=true;
        ArrayList<String> header=new ArrayList<String>();
        ArrayList<Integer> aligns=new ArrayList<Integer>(); // -1 l 0 c 1 r
        ArrayList<ArrayList<String>> rows=new ArrayList<ArrayList<String>>();
        ArrayList<String> items=new ArrayList<String>();
        ArrayList<Integer> depths=new ArrayList<Integer>();
        ArrayList<Boolean> ordered=new ArrayList<Boolean>();
        String sig(){ // identity for incremental reuse
            StringBuilder b=new StringBuilder(type).append('|').append(level)
                .append('|').append(lang).append('|').append(text);
            for(String h:header)b.append('|').append(h);
            for(ArrayList<String> r:rows)for(String c:r)b.append('|').append(c);
            for(int i=0;i<items.size();i++)
                b.append('|').append(depths.get(i)).append(items.get(i));
            return b.toString();
        }
    }
    static class Span {
        String text,kind,link="";
        Span(String t,String k){text=t;kind=k;}
    }
    static String fmtThink(long ms){
        if(ms<0)ms=0;
        double s=ms/1000.0;
        if(s<60)return String.format(Locale.US,"%.1fs",s);
        int m=(int)(s/60);double r=s-m*60;
        return m+"分"+String.format(Locale.US,"%.1f",r)+"秒";
    }
    static boolean isTableSep(String ln){
        String t=ln.trim();
        if(!t.contains("-")||!t.contains("|"))return false;
        return t.matches("[|:\\-\\s]+");
    }
    static ArrayList<String> splitRow(String ln){
        String t=ln.trim();
        if(t.startsWith("|"))t=t.substring(1);
        if(t.endsWith("|")&&!t.endsWith("\\|"))t=t.substring(0,t.length()-1);
        ArrayList<String> out=new ArrayList<String>();
        for(String c:t.split("\\|",-1))out.add(c.trim().replace("\\|","|"));
        return out;
    }
    // LRU parse cache: long histories re-render on every rebuild;
    // identical markdown must not re-parse. Key = length+hash.
    static final LinkedHashMap<String,ArrayList<Block>> CACHE=
        new LinkedHashMap<String,ArrayList<Block>>(64,0.75f,true){
            protected boolean removeEldestEntry(Map.Entry<String,ArrayList<Block>> e){
                return size()>200;}};
    static ArrayList<Block> parseCached(String md){
        if(md==null)return parse(md);
        String key=md.length()+":"+md.hashCode();
        synchronized(CACHE){
            ArrayList<Block> hit=CACHE.get(key);
            if(hit!=null)return hit;}
        ArrayList<Block> parsed=parse(md);
        synchronized(CACHE){CACHE.put(key,parsed);}
        return parsed;}
    static int cacheSize(){synchronized(CACHE){return CACHE.size();}}
    static ArrayList<Block> parse(String md){
        ArrayList<Block> out=new ArrayList<Block>();
        if(md==null)return out;
        String[] lines=md.replace("\r\n","\n").split("\n",-1);
        int i=0;
        while(i<lines.length){
            String ln=lines[i],t=ln.trim();
            if(t.length()==0){i++;continue;}
            if(t.startsWith("```")){
                Block b=new Block();b.type="code";
                b.lang=t.substring(3).trim().split("\\s+")[0];
                StringBuilder sb=new StringBuilder();i++;b.closed=false;
                while(i<lines.length){
                    if(lines[i].trim().startsWith("```")){b.closed=true;i++;break;}
                    if(sb.length()>0)sb.append("\n");
                    sb.append(lines[i]);i++;
                }
                b.text=sb.toString();out.add(b);continue;
            }
            if(t.matches("(-{3,}|\\*{3,}|_{3,})")){
                Block b=new Block();b.type="hr";out.add(b);i++;continue;
            }
            Matcher hm=Pattern.compile("^(#{1,6})\\s+(.*)$").matcher(t);
            if(hm.matches()){
                Block b=new Block();b.type="h";b.level=hm.group(1).length();
                b.text=hm.group(2).trim();out.add(b);i++;continue;
            }
            // table: header row + separator row (separator may be partial
            // while streaming, e.g. |---|-- )
            if(t.contains("|")&&i+1<lines.length&&isTableSep(lines[i+1])){
                Block b=new Block();b.type="table";
                b.header=splitRow(t);
                for(String c:splitRow(lines[i+1])){
                    String s=c.trim();
                    b.aligns.add(s.startsWith(":")&&s.endsWith(":")&&s.length()>1?0
                        :s.endsWith(":")?1:-1);
                }
                while(b.aligns.size()<b.header.size())b.aligns.add(-1);
                i+=2;
                while(i<lines.length&&lines[i].trim().contains("|")
                        &&lines[i].trim().length()>0){
                    ArrayList<String> r=splitRow(lines[i]);
                    while(r.size()<b.header.size())r.add("");
                    while(r.size()>b.header.size())r.remove(r.size()-1);
                    b.rows.add(r);i++;
                }
                out.add(b);continue;
            }
            if(t.startsWith(">")){
                Block b=new Block();b.type="quote";
                StringBuilder sb=new StringBuilder();
                while(i<lines.length&&lines[i].trim().startsWith(">")){
                    if(sb.length()>0)sb.append("\n");
                    sb.append(lines[i].trim().replaceFirst("^>\\s?",""));i++;
                }
                b.text=sb.toString();out.add(b);continue;
            }
            if(isListItem(ln)){
                Block b=new Block();b.type="list";
                while(i<lines.length&&isListItem(lines[i])){
                    String raw=lines[i];
                    int indent=0;
                    while(indent<raw.length()&&raw.charAt(indent)==' ')indent++;
                    String s=raw.trim();
                    boolean ord=s.matches("^\\d+[.)]\\s+.*");
                    s=s.replaceFirst("^([-*+]|\\d+[.)])\\s+","");
                    // task list checkbox
                    s=s.replaceFirst("^\\[( |x|X)\\]\\s+",
                        s.startsWith("[x]")||s.startsWith("[X]")?"☑ ":"☐ ");
                    b.items.add(s);b.depths.add(Math.min(3,indent/2));
                    b.ordered.add(ord);i++;
                }
                out.add(b);continue;
            }
            // paragraph: gather until blank / block starter; a following
            // separator turns the last line into a table header instead
            StringBuilder sb=new StringBuilder(t);i++;
            while(i<lines.length){
                String n=lines[i],nt=n.trim();
                if(nt.length()==0)break;
                if(nt.startsWith("```")||nt.startsWith("#")||nt.startsWith(">")
                    ||isListItem(n)||nt.matches("(-{3,}|\\*{3,}|_{3,})"))break;
                if(nt.contains("|")&&i+1<lines.length&&isTableSep(lines[i+1]))break;
                sb.append("\n").append(nt);i++;
            }
            Block b=new Block();b.type="p";b.text=sb.toString();out.add(b);
        }
        return out;
    }
    static boolean isListItem(String ln){
        return ln.trim().matches("^([-*+]|\\d+[.)])\\s+.*");
    }
    // count of leading blocks identical between two parses (reuse views)
    static int stablePrefix(ArrayList<Block> a,ArrayList<Block> b){
        int n=0;
        while(n<a.size()&&n<b.size()&&a.get(n).sig().equals(b.get(n).sig()))n++;
        return n;
    }
    // ---- inline ----
    static ArrayList<Span> inline(String s){
        ArrayList<Span> out=new ArrayList<Span>();
        if(s==null)return out;
        int i=0;StringBuilder plain=new StringBuilder();
        while(i<s.length()){
            char c=s.charAt(i);
            if(c=='`'){
                int e=s.indexOf('`',i+1);
                if(e>i){flush(out,plain);
                    out.add(new Span(s.substring(i+1,e),"code"));i=e+1;continue;}
            }
            if(c=='*'&&i+1<s.length()&&s.charAt(i+1)=='*'){
                int e=s.indexOf("**",i+2);
                if(e>i){flush(out,plain);
                    for(Span sp:inline(s.substring(i+2,e))){
                        if(sp.kind.equals("plain"))sp.kind="bold";
                        out.add(sp);}
                    i=e+2;continue;}
            }
            if(c=='~'&&i+1<s.length()&&s.charAt(i+1)=='~'){
                int e=s.indexOf("~~",i+2);
                if(e>i){flush(out,plain);
                    out.add(new Span(s.substring(i+2,e),"strike"));i=e+2;continue;}
            }
            if(c=='*'||c=='_'){
                int e=s.indexOf(c,i+1);
                if(e>i+1){flush(out,plain);
                    out.add(new Span(s.substring(i+1,e),"italic"));i=e+1;continue;}
            }
            if(c=='['){
                int cb=s.indexOf("](",i);
                int cp=cb<0?-1:s.indexOf(')',cb+2);
                if(cb>i&&cp>cb){flush(out,plain);
                    Span sp=new Span(s.substring(i+1,cb),"link");
                    sp.link=s.substring(cb+2,cp).trim();out.add(sp);
                    i=cp+1;continue;}
            }
            if(c=='h'&&(s.startsWith("http://",i)||s.startsWith("https://",i))){
                int e=i;
                while(e<s.length()&&!Character.isWhitespace(s.charAt(e))
                    &&s.charAt(e)!='）'&&s.charAt(e)!=')')e++;
                flush(out,plain);
                Span sp=new Span(s.substring(i,e),"link");
                sp.link=sp.text;out.add(sp);i=e;continue;
            }
            plain.append(c);i++;
        }
        flush(out,plain);
        return out;
    }
    static void flush(ArrayList<Span> out,StringBuilder p){
        if(p.length()>0){out.add(new Span(p.toString(),"plain"));p.setLength(0);}
    }
    // ---- code highlight ----
    static final HashSet<String> KW=new HashSet<String>(Arrays.asList(
        // IOS
        "enable","configure","terminal","interface","ip","address","no","shutdown",
        "switchport","mode","access","vlan","trunk","allowed","encapsulation","dot1q",
        "route","router","rip","ospf","network","version","hostname","line","console",
        "password","login","service","crypto","nat","inside","outside","source","list",
        "permit","deny","access-list","show","ping","traceroute","copy","write","exit",
        "end","description","speed","duplex","channel-group","standby","dhcp","pool",
        "default-router","dns-server","excluded-address","area","neighbor","passive-interface",
        "redistribute","static","connected","subinterface","native","spanning-tree",
        // generic
        "def","class","return","if","else","elif","for","while","import","from","print",
        "function","var","let","const","new","public","private","void","int","string",
        "true","false","null","None","True","False","echo","sudo","apt","systemctl"));
    static ArrayList<Span> highlight(String code){
        ArrayList<Span> out=new ArrayList<Span>();
        if(code==null)return out;
        String[] lines=code.split("\n",-1);
        for(int li=0;li<lines.length;li++){
            if(li>0)out.add(new Span("\n","plain"));
            highlightLine(lines[li],out);
        }
        return out;
    }
    static void highlightLine(String ln,ArrayList<Span> out){
        int i=0;
        while(i<ln.length()){
            char c=ln.charAt(i);
            if(c=='!'||c=='#'){out.add(new Span(ln.substring(i),"comment"));return;}
            if(c=='/'&&i+1<ln.length()&&ln.charAt(i+1)=='/'){
                out.add(new Span(ln.substring(i),"comment"));return;}
            if(c=='"'||c=='\''){
                int e=ln.indexOf(c,i+1);if(e<0)e=ln.length()-1;
                out.add(new Span(ln.substring(i,e+1),"str"));i=e+1;continue;
            }
            Matcher ip=Pattern.compile(
                "\\d{1,3}(\\.\\d{1,3}){3}(/\\d{1,2})?").matcher(ln.substring(i));
            if(Character.isDigit(c)&&ip.lookingAt()){
                out.add(new Span(ip.group(),"ip"));i+=ip.group().length();continue;
            }
            Matcher ifc=Pattern.compile(
                "(?i)(FastEthernet|GigabitEthernet|Serial|Vlan|Loopback|Fa|Gi|Se|Lo)"
                +"\\d+(/\\d+){0,2}(\\.\\d+)?").matcher(ln.substring(i));
            if(Character.isLetter(c)&&ifc.lookingAt()){
                out.add(new Span(ifc.group(),"iface"));i+=ifc.group().length();continue;
            }
            if(Character.isLetter(c)||c=='_'||c=='-'){
                int e=i;
                while(e<ln.length()&&(Character.isLetterOrDigit(ln.charAt(e))
                    ||ln.charAt(e)=='-'||ln.charAt(e)=='_'))e++;
                String w=ln.substring(i,e);
                out.add(new Span(w,KW.contains(w.toLowerCase(Locale.US))?"kw":"plain"));
                i=e;continue;
            }
            if(Character.isDigit(c)){
                int e=i;
                while(e<ln.length()&&(Character.isDigit(ln.charAt(e))
                    ||ln.charAt(e)=='.'))e++;
                out.add(new Span(ln.substring(i,e),"num"));i=e;continue;
            }
            out.add(new Span(String.valueOf(c),"plain"));i++;
        }
    }
}
