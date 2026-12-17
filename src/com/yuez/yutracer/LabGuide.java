package com.yuez.yutracer;
import java.util.*;
import java.util.regex.*;

// v2.2 lab-guide reading model: turns the stored steps prose into short
// numbered step rows with commands extracted into copyable code blocks.
// Pure logic (no Android) so JVM tests can verify every lab parses into
// short steps and no command is lost.
class LabGuide {
    static class Step {
        String group="";           // e.g. 实验A RIP ("" = none)
        String text="";            // short instruction, commands removed
        ArrayList<String> cmds=new ArrayList<String>();
    }

    // Command starters recognised inside step prose. Arguments run until a
    // Chinese character or sentence punctuation, so "ping 192.168.0.3 通"
    // extracts "ping 192.168.0.3" and leaves "通" in the text.
    private static final String ARG="[A-Za-z0-9.:_<>\\- ]*";
    private static final Pattern CMD=Pattern.compile(
        "(enable|configure terminal|end|exit"
        +"|vlan \\d+|interface [A-Za-z0-9./]+"
        +"|switchport (?:mode (?:access|trunk)|access vlan \\d+|trunk allowed vlan [0-9,\\-]+)"
        +"|router (?:rip|ospf \\d+)|version 2"
        +"|network (?:\\d|<)"+ARG+"|ip route "+ARG+"|no ip route "+ARG
        +"|ip address "+ARG+"|encapsulation dot1Q \\d+"
        +"|no shutdown|shutdown"
        +"|show [a-z][a-z \\-]*[a-z]"
        +"|ping [A-Za-z0-9.\\-]+|ipconfig(?: /all)?"
        +"|access-list "+ARG+"|ip access-group \\S+ (?:in|out)"
        +"|ip nat (?:inside|outside)|ip nat "+ARG+"|default-router "+ARG
        +"|ip dhcp "+ARG+")");

    static boolean isCommandLine(String line){
        String s=line.trim();
        if(s.length()==0)return false;
        Matcher m=CMD.matcher(s);
        return m.lookingAt()&&m.end()>=Math.min(s.length(),4);
    }

    // Extract commands from one step's prose; returns cleaned text.
    static String extract(Step st,String raw){
        String text=raw;
        Matcher m=CMD.matcher(text);
        StringBuilder kept=new StringBuilder();int last=0;
        while(m.find()){
            String cmd=m.group(1).trim().replaceAll("\\s+"," ")
                .replaceAll("[\\s.]+$","");
            // a bare "end"/"exit" inside Chinese prose is not a command
            if((cmd.equals("end")||cmd.equals("exit"))
                &&m.start()>0&&isCjk(text.charAt(m.start()-1)))continue;
            kept.append(text.substring(last,m.start()));
            last=m.end();
            st.cmds.add(cmd); // keep order+dups: config sequences repeat switchport/exit
        }
        kept.append(text.substring(last));
        String t=kept.toString();
        t=t.replaceAll("\\s*[→]+\\s*"," ").replaceAll("\\s+[/／]\\s+"," ");
        t=t.replaceAll("[；;]"," ").replaceAll("(^|\\s)/+(?=\\s|$)"," ");
        t=t.replaceAll("（\\s*）","").replaceAll("\\(\\s*\\)","");
        t=t.replaceAll("[：:，,；;、]\\s*$","");
        t=t.replaceAll("^\\s*[：:，,；;、]\\s*","");
        t=t.replaceAll("\\s+"," ").trim();
        t=t.replaceAll("([：:])\\s*([，。])","$2");
        if(t.endsWith("：")||t.endsWith(":"))t=t.substring(0,t.length()-1).trim();
        return t;
    }
    private static boolean isCjk(char c){return c>=0x4E00&&c<=0x9FFF;}

    static ArrayList<Step> parse(String steps){
        ArrayList<Step> out=new ArrayList<Step>();
        String group="";
        for(String rawLine:steps.split("\n")){
            String line=rawLine.trim();
            if(line.length()==0)continue;
            // 【实验A RIP】rest... -> group header + step from rest
            if(line.startsWith("【")){
                int close=line.indexOf('】');
                if(close>0){
                    group=line.substring(1,close).trim();
                    line=line.substring(close+1).trim();
                    if(line.length()==0)continue;
                }
            }
            Matcher num=Pattern.compile("^(\\d+)[.、]\\s*(.*)$").matcher(line);
            if(num.matches()){
                Step st=new Step();st.group=group;
                st.text=extract(st,num.group(2));
                out.add(st);
            }else if(out.isEmpty()||!out.get(out.size()-1).group.equals(group)){
                Step st=new Step();st.group=group;
                st.text=extract(st,line);
                out.add(st);
            }else{
                Step st=out.get(out.size()-1);
                String more=extract(st,line);
                if(more.length()>0)
                    st.text=(st.text.length()>0?st.text+" ":"")+more;
            }
        }
        // drop steps that became empty shells with no commands either
        Iterator<Step> it=out.iterator();
        while(it.hasNext()){Step s=it.next();
            if(s.text.length()==0&&s.cmds.isEmpty())it.remove();
            else if(s.text.length()==0)s.text="执行命令：";}
        return out;
    }

    // Command-list block -> lines, prose kept as-is (UI styles by kind).
    static ArrayList<String> commandLines(String commands){
        ArrayList<String> out=new ArrayList<String>();
        for(String ln:commands.split("\n")){
            String s=ln.trim();
            if(s.length()>0)out.add(s);
        }
        return out;
    }
}
