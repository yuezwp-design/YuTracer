package com.yuez.yutracer;
import java.util.*;
// Inline terminal state machine: committed transcript + editable current line.
// No Android imports so JVM tests can exercise typing/history/paste/interrupt.
public class TermCore {
    public interface Listener {
        void onSubmit(String line);          // Enter pressed, line ready to execute
        String onComplete(String line);      // Tab: return completed line, or "line\noptions"
    }
    public Listener listener;
    public String prompt="";
    final StringBuilder transcript=new StringBuilder();
    final StringBuilder line=new StringBuilder();
    public int cursor=0;
    public final ArrayList<String> history=new ArrayList<String>();
    int histIdx=-1; String histStash="";
    public boolean running=false;
    int composingStart=-1,composingLen=0; // IME composition range inside line            // ping/traceroute streaming: typing ignored
    final ArrayDeque<String> queue=new ArrayDeque<String>();

    public void setPrompt(String p){prompt=p;}
    public String line(){return line.toString();}
    public String transcript(){return transcript.toString();}
    public void append(String s){transcript.append(s);}
    public void clear(){transcript.setLength(0);}
    // Full text to render: transcript + prompt + current line (+ trailing space cell for cursor)
    public String renderText(){return transcript.toString()+prompt+line.toString()+" ";}
    public int cursorIndex(){return transcript.length()+prompt.length()+cursor;}


    // ---- IME composition (Chinese input method) ----
    // Composing text lives inline in the line (shown underlined by the view);
    // each setComposingText replaces the previous composition, commitText
    // replaces it with the final text exactly once -- never duplicated.
    public boolean hasComposing(){return composingStart>=0&&composingLen>0;}
    public int composingStart(){return hasComposing()?composingStart:-1;}
    public int composingEnd(){return hasComposing()?composingStart+composingLen:-1;}
    public void finishComposing(){composingStart=-1;composingLen=0;}
    public void setComposingText(String text){
        if(running)return;
        if(text==null)text="";
        if(composingStart>=0){
            line.delete(composingStart,composingStart+composingLen);
            cursor=composingStart;
        }else composingStart=cursor;
        line.insert(composingStart,text);
        composingLen=text.length();
        cursor=composingStart+composingLen;
        if(composingLen==0)finishComposing();
    }
    public void commitText(String text){
        if(running)return;
        if(text==null)text="";
        if(composingStart>=0){
            line.delete(composingStart,composingStart+composingLen);
            cursor=composingStart;finishComposing();
        }
        insert(text);
    }
    // IME deleteSurroundingText: during composition it edits the
    // composition first; otherwise plain backspace/delete-forward.
    public void deleteSurrounding(int before,int after){
        if(running)return;
        for(int i=0;i<before;i++){
            if(cursor<=0)break;
            boolean inComp=hasComposing()&&cursor>composingStart
                &&cursor<=composingStart+composingLen;
            line.deleteCharAt(cursor-1);cursor--;
            if(inComp){composingLen--;if(composingLen<=0)finishComposing();}
            else if(hasComposing()&&cursor<composingStart)composingStart--;
        }
        for(int i=0;i<after;i++){
            if(cursor>=line.length())break;
            boolean inComp=hasComposing()&&cursor>=composingStart
                &&cursor<composingStart+composingLen;
            line.deleteCharAt(cursor);
            if(inComp){composingLen--;if(composingLen<=0)finishComposing();}
        }
    }
    public void insert(String s){
        if(running||s==null)return;
        finishComposing();
        for(int i=0;i<s.length();i++){
            char c=s.charAt(i);
            if(c=='\n'||c=='\r'){submit();continue;}
            if(c=='\t'){tab();continue;}
            if(c<0x20)continue;
            line.insert(cursor,c);cursor++;
        }
    }
    public void backspace(){
        if(running||cursor<=0)return;
        finishComposing();
        line.deleteCharAt(cursor-1);cursor--;
    }
    public void deleteForward(){
        if(running||cursor>=line.length())return;
        line.deleteCharAt(cursor);
    }
    public void moveLeft(){if(!running&&cursor>0)cursor--;}
    public void moveRight(){if(!running&&cursor<line.length())cursor++;}
    public void home(){if(!running)cursor=0;}
    public void end(){if(!running)cursor=line.length();}
    public void killLine(){if(!running){finishComposing();line.setLength(0);cursor=0;}} // Ctrl+U
    public void killToEnd(){if(!running){finishComposing();line.setLength(cursor);}}      // Ctrl+K

    public void historyUp(){
        if(running||history.isEmpty())return;
        if(histIdx<0){histStash=line.toString();histIdx=history.size()-1;}
        else if(histIdx>0)histIdx--;
        setLine(history.get(histIdx));
    }
    public void historyDown(){
        if(running||histIdx<0)return;
        histIdx++;
        if(histIdx>=history.size()){histIdx=-1;setLine(histStash);}
        else setLine(history.get(histIdx));
    }
    void setLine(String s){finishComposing();line.setLength(0);line.append(s);cursor=line.length();}

    public void tab(){
        if(running||listener==null)return;
        String done=listener.onComplete(line.toString());
        if(done==null)return;
        int nl=done.indexOf('\n');
        if(nl>=0){ // ambiguous: show options above a fresh prompt, keep typed line
            transcript.append(prompt).append(line).append("\n");
            transcript.append(done.substring(nl+1)).append("\n");
            setLine(done.substring(0,nl));
        }else setLine(done);
    }

    // Enter: commit prompt+line to transcript, hand line to listener.
    public void submit(){
        if(running)return;
        finishComposing();
        String l=line.toString();
        transcript.append(prompt).append(l).append("\n");
        line.setLength(0);cursor=0;histIdx=-1;histStash="";
        if(l.trim().length()>0&&(history.isEmpty()
            ||!history.get(history.size()-1).equals(l)))history.add(l);
        if(listener!=null)listener.onSubmit(l);
    }
    // Submit a synthetic line (e.g. "?" shortcut) replacing current input echo.
    public void submitText(String text){
        if(running)return;
        setLine(text);submit();
    }
    // Ctrl+C: interrupt streaming output, or abandon current line.
    // Returns true if it interrupted a running command.
    public boolean ctrlC(){
        boolean was=running;running=false;queue.clear();finishComposing();
        if(was){transcript.append("^C\n");}
        else{transcript.append(prompt).append(line).append("^C\n");
            line.setLength(0);cursor=0;histIdx=-1;}
        return was;
    }
    // Paste: multi-line executes sequentially; lines after the first queue
    // behind a running (streaming) command. Returns lines submitted now count.
    public void paste(String text){
        if(text==null||text.length()==0)return;
        String[] parts=text.replace("\r\n","\n").replace('\r','\n').split("\n",-1);
        for(int i=0;i<parts.length;i++){
            String part=parts[i];
            boolean last=i==parts.length-1;
            if(running){ // queue whole remaining lines (incl. trailing partial handled on drain)
                if(!last)queue.add(part);
                else if(part.length()>0)queue.add("\0"+part); // partial: type, don't submit
                continue;
            }
            insert(part);
            if(!last)submit();
        }
    }
    // After streaming finishes: drain queued paste lines one submit at a time.
    // Returns true if a line was submitted (listener may set running again).
    public boolean drainQueue(){
        if(running||queue.isEmpty())return false;
        String next=queue.poll();
        if(next.startsWith("\0")){insert(next.substring(1));return false;}
        insert(next);submit();return true;
    }
    public boolean hasQueued(){return !queue.isEmpty();}
}
