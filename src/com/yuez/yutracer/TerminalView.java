package com.yuez.yutracer;
import android.content.Context;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.text.Spannable;
import android.text.SpannableString;
import android.text.style.BackgroundColorSpan;
import android.text.style.ForegroundColorSpan;
import android.text.style.UnderlineSpan;
import android.view.KeyEvent;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.inputmethod.BaseInputConnection;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.view.inputmethod.InputMethodManager;
import android.widget.TextView;

// True inline terminal: no EditText. Typing echoes at the prompt via an
// InputConnection (IME composition safe), blinking block cursor.
public class TerminalView extends TextView {
    public final TermCore core=new TermCore();
    public Runnable onChanged;      // activity: scroll to bottom
    public Runnable onCtrlC;        // activity: cancel streaming callbacks
    boolean cursorOn=true, selectMode=false, iosMode=false;
    GestureDetector gestures;
    final Handler blink=new Handler(Looper.getMainLooper());
    final Runnable blinkRun=new Runnable(){public void run(){
        cursorOn=!cursorOn;updateCursorSpan();
        blink.postDelayed(this,530);}};
    // Blink mutates only cursor spans: no full re-layout, and it
    // never fires onChanged, so scrollback is not yanked to bottom.
    void updateCursorSpan(){
        CharSequence cs=getText();
        if(!(cs instanceof Spannable)){refresh();return;}
        Spannable sp=(Spannable)cs;
        for(BackgroundColorSpan x:sp.getSpans(0,sp.length(),BackgroundColorSpan.class))
            sp.removeSpan(x);
        for(ForegroundColorSpan x:sp.getSpans(0,sp.length(),ForegroundColorSpan.class))
            sp.removeSpan(x);
        String txt=core.renderText();
        if(txt.length()!=sp.length()){refresh();return;}
        int ci=Math.min(core.cursorIndex(),txt.length()-1);
        if(cursorOn&&!selectMode&&ci>=0){
            sp.setSpan(new BackgroundColorSpan(0xFFB9D6F2),ci,ci+1,
                Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
            sp.setSpan(new ForegroundColorSpan(0xFF000000),ci,ci+1,
                Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);}
        invalidate();}

    public TerminalView(Context ctx){
        super(ctx);
        setTextColor(0xFFF2F2F2);
        setTypeface(Typeface.MONOSPACE);
        setLineSpacing(0,1.15f);
        setLetterSpacing(0f);
        setFocusable(true);setFocusableInTouchMode(true);
        setCursorVisible(false);
        gestures=new GestureDetector(ctx,new GestureDetector.SimpleOnGestureListener(){
            @Override public boolean onSingleTapUp(MotionEvent e){
                if(selectMode)exitSelectMode();else focusKeyboard();
                return true;}
            @Override public void onLongPress(MotionEvent e){
                if(!selectMode)enterSelectMode();}
        });
    }
    @Override protected void onAttachedToWindow(){
        super.onAttachedToWindow();blink.postDelayed(blinkRun,530);}
    @Override protected void onDetachedFromWindow(){
        blink.removeCallbacks(blinkRun);super.onDetachedFromWindow();}

    public void refresh(){
        String txt=core.renderText();
        SpannableString sp=new SpannableString(txt);
        int ci=Math.min(core.cursorIndex(),txt.length()-1);
        if(core.hasComposing()){
            int base=core.transcript().length()+core.prompt.length();
            int cs=Math.min(base+core.composingStart(),txt.length());
            int ce=Math.min(base+core.composingEnd(),txt.length());
            if(ce>cs)sp.setSpan(new UnderlineSpan(),cs,ce,
                Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        if(cursorOn&&!selectMode){
            sp.setSpan(new BackgroundColorSpan(0xFFB9D6F2),ci,ci+1,
                Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
            sp.setSpan(new ForegroundColorSpan(0xFF000000),ci,ci+1,
                Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        setText(sp,BufferType.SPANNABLE);
        if(onChanged!=null)onChanged.run();
    }
    public void focusKeyboard(){
        requestFocus();
        InputMethodManager imm=(InputMethodManager)
            getContext().getSystemService(Context.INPUT_METHOD_SERVICE);
        if(imm!=null)imm.showSoftInput(this,InputMethodManager.SHOW_IMPLICIT);
    }
    @Override public boolean onTouchEvent(MotionEvent e){
        gestures.onTouchEvent(e);
        if(selectMode)return super.onTouchEvent(e);
        return true; // parent ScrollView still intercepts drags for scrollback
    }
    public void enterSelectMode(){
        selectMode=true;setTextIsSelectable(true);refresh();
    }
    public void exitSelectMode(){
        selectMode=false;setTextIsSelectable(false);refresh();focusKeyboard();
    }

    @Override public boolean onCheckIsTextEditor(){return true;}

    // Normal text input so the user's Chinese IME works with composition
    // and candidate selection. Password-style / no-suggestion input types
    // force a keyboard with no composition -- never use them here.
    static final int IME_INPUT_TYPE=InputType.TYPE_CLASS_TEXT
        |InputType.TYPE_TEXT_VARIATION_NORMAL;

    @Override public InputConnection onCreateInputConnection(EditorInfo out){
        out.inputType=IME_INPUT_TYPE;
        out.imeOptions=EditorInfo.IME_FLAG_NO_EXTRACT_UI
            |EditorInfo.IME_FLAG_NO_FULLSCREEN;
        out.initialSelStart=core.cursor;
        out.initialSelEnd=core.cursor;
        return new BaseInputConnection(this,false){
            @Override public boolean commitText(CharSequence text,int pos){
                core.commitText(text==null?"":text.toString());
                cursorOn=true;refresh();return true;}
            @Override public boolean setComposingText(CharSequence text,int pos){
                core.setComposingText(text==null?"":text.toString());
                cursorOn=true;refresh();return true;}
            @Override public boolean finishComposingText(){
                core.finishComposing();refresh();return true;}
            @Override public boolean deleteSurroundingText(int before,int after){
                core.deleteSurrounding(before,after);
                cursorOn=true;refresh();return true;}
            @Override public boolean deleteSurroundingTextInCodePoints(int before,int after){
                return deleteSurroundingText(before,after);}
            @Override public CharSequence getTextBeforeCursor(int n,int flags){
                String l=core.line();
                return l.substring(Math.max(0,core.cursor-n),core.cursor);}
            @Override public CharSequence getTextAfterCursor(int n,int flags){
                String l=core.line();
                return l.substring(core.cursor,Math.min(l.length(),core.cursor+n));}
            @Override public CharSequence getSelectedText(int flags){return null;}
            @Override public int getCursorCapsMode(int reqModes){return 0;}
            @Override public boolean performEditorAction(int actionCode){
                core.submit();cursorOn=true;refresh();return true;}
            @Override public boolean sendKeyEvent(KeyEvent ev){
                if(ev.getAction()==KeyEvent.ACTION_DOWN
                    &&handleKey(ev.getKeyCode(),ev))return true;
                return super.sendKeyEvent(ev);}
        };
    }
    @Override public boolean onKeyDown(int keyCode,KeyEvent ev){
        if(handleKey(keyCode,ev))return true;
        return super.onKeyDown(keyCode,ev);
    }
    boolean handleKey(int keyCode,KeyEvent ev){
        boolean ctrl=ev.isCtrlPressed();
        switch(keyCode){
            case KeyEvent.KEYCODE_ENTER:
            case KeyEvent.KEYCODE_NUMPAD_ENTER:
                core.submit();break;
            case KeyEvent.KEYCODE_DEL:core.backspace();break;
            case KeyEvent.KEYCODE_FORWARD_DEL:core.deleteForward();break;
            case KeyEvent.KEYCODE_DPAD_LEFT:core.moveLeft();break;
            case KeyEvent.KEYCODE_DPAD_RIGHT:core.moveRight();break;
            case KeyEvent.KEYCODE_DPAD_UP:core.historyUp();break;
            case KeyEvent.KEYCODE_DPAD_DOWN:core.historyDown();break;
            case KeyEvent.KEYCODE_MOVE_HOME:core.home();break;
            case KeyEvent.KEYCODE_MOVE_END:core.end();break;
            case KeyEvent.KEYCODE_TAB:core.tab();break;
            case KeyEvent.KEYCODE_C:
                if(!ctrl)return false;
                if(core.ctrlC()&&onCtrlC!=null)onCtrlC.run();
                break;
            case KeyEvent.KEYCODE_Z:
                if(!ctrl)return false;
                if(iosMode)core.submitText("end");break; // IOS Ctrl+Z -> privileged exec
            case KeyEvent.KEYCODE_U:
                if(!ctrl)return false;core.killLine();break;
            case KeyEvent.KEYCODE_K:
                if(!ctrl)return false;core.killToEnd();break;
            case KeyEvent.KEYCODE_A:
                if(!ctrl)return false;core.home();break;
            case KeyEvent.KEYCODE_E:
                if(!ctrl)return false;core.end();break;
            default:
                int ch=ev.getUnicodeChar();
                if(ch>=0x20&&!ctrl){core.insert(String.valueOf((char)ch));break;}
                return false;
        }
        cursorOn=true;refresh();return true;
    }
}
