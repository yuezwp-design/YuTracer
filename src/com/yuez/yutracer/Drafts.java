package com.yuez.yutracer;
import java.util.*;
// Per-key draft store: text + selection, persisted as JSON.
// Root fix for "message loading clears the input box": page rebuilds
// recreate EditTexts, so every input restores its draft from here and
// writes back on each keystroke. Only an explicit clear (after a
// successful send / save) removes a draft.
class Drafts{
    static class Draft{
        String text="";int selS=0,selE=0;
        Draft(){}
        Draft(String t,int s,int e){text=t==null?"":t;
            selS=clamp(s);selE=clamp(e);if(selE<selS)selE=selS;}
        int clamp(int v){return Math.max(0,Math.min(v,text.length()));}
    }
    final LinkedHashMap<String,Draft> map=new LinkedHashMap<String,Draft>();
    // empty text = no draft (user cleared it themselves)
    void put(String key,String text,int selS,int selE){
        if(key==null||key.length()==0)return;
        if(text==null||text.length()==0){map.remove(key);return;}
        map.put(key,new Draft(text,selS,selE));
        while(map.size()>200){ // prune oldest
            Iterator<String> it=map.keySet().iterator();
            it.next();it.remove();}
    }
    Draft get(String key){return key==null?null:map.get(key);}
    String text(String key){Draft d=get(key);return d==null?"":d.text;}
    void clear(String key){if(key!=null)map.remove(key);}
    int size(){return map.size();}
    String toJson(){
        StringBuilder b=new StringBuilder("{");boolean f=true;
        for(Map.Entry<String,Draft> e:map.entrySet()){
            if(!f)b.append(",");f=false;
            Draft d=e.getValue();
            b.append(Json.q(e.getKey())).append(":{\"t\":").append(Json.q(d.text))
             .append(",\"s\":").append(d.selS)
             .append(",\"e\":").append(d.selE).append("}");
        }
        return b.append("}").toString();
    }
    static Drafts fromJson(String json){
        Drafts d=new Drafts();
        if(json==null||json.trim().length()==0)return d;
        try{
            Map<String,Object> m=Json.map(new Json.P(json).val());
            for(Map.Entry<String,Object> e:m.entrySet()){
                Map<String,Object> v=Json.map(e.getValue());
                String t=Json.str(v,"t");
                if(t.length()>0&&!e.getKey().startsWith("in:"))d.map.put(e.getKey(),
                    new Draft(t,Json.num(v,"s",t.length()),
                        Json.num(v,"e",t.length())));
            }
        }catch(Exception ignore){}
        return d;
    }
}
