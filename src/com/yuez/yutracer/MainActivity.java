package com.yuez.yutracer;
import android.app.*;
import android.content.*;
import android.content.res.Configuration;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.*;
import android.net.Uri;
import android.os.*;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;

public class MainActivity extends Activity {
    Project project; String page="canvas";
    String themeMode="system"; boolean dark=false;
    int bg,surface,surface2,text,muted,border,accent,accentSoft,accentFill,onAccent,workspace,grid;
    int danger,success,warn; // D-5: >=4.5 contrast on surface/bg both themes
    String trayCat="路由器"; String traySub="router";
    String toolMode="select"; boolean simMode=false; int pduFirst=-1;
    LinearLayout simPanel; ArrayList<String> simSteps=new ArrayList<String>();
    ArrayList<Device> simPath=new ArrayList<Device>(); int simIdx=0; boolean simOk=false;
    String simTitle=""; Handler animHandler=new Handler(Looper.getMainLooper());
    boolean simAuto=false;
    TextView coordView,timerView; long elapsedSec=0; int timerSpeed=1;
    Handler timerHandler=new Handler(Looper.getMainLooper());
    String devTab="命令行"; Device dialogDev=null;
    static final int PT_BLUE=0xFF2C6799, PT_BLUE_DARK=0xFF1D4A6E, PT_BLUE_LIGHT=0xFF35719F;
    String cableChoice="auto"; boolean linkMode=false; int linkFirst=-1;
    PortPicker portPicker=new PortPicker(); PopupWindow portPopup=null; boolean optAutoPort=false;
    CanvasView canvas; LinearLayout selPanel; float savedScale=0,savedOffX=20,savedOffY=20; boolean viewReset=false;
    Cli cli; Device cliDev; ArrayList<String> termHist=new ArrayList<String>(); int histIdx=-1;
    Device pcDev; String pcTermMode="cmd"; float termFont=12.5f; boolean pingAnim=false;
    static final int REQ_EXPORT=41,REQ_IMPORT=42,REQ_TOOL_JSON=43;
    String pendingToolJson="";
    // PT Mobile options (persisted)
    boolean optPortLabels=true,optNameLabels=true,optModelLabels=true,optUndoDelete=true;
    float simSpeed=1.0f;
    // zone 10 PDU list + simulation event list panels
    boolean showPduList=false,showEventList=true;
    ArrayList<Engine.SimEvent> simEvents=new ArrayList<Engine.SimEvent>();
    java.util.HashSet<String> captureFilter=new java.util.HashSet<String>(
        java.util.Arrays.asList("ARP","ICMP","TCP","UDP","DHCP","DNS","HTTP"));
    Device simSrc=null,simDst=null; String simProto="ICMP"; int simPort=0;
    int cpduFirst=-1;
    String curLabTitle=""; String settingsCat=""; int physLevel=2; String configSel="全局设置";
    Placement placement=new Placement(); boolean trayExpanded=true;
    LinearLayout hintPanel; String statusMsg=""; long statusUntil=0;
    View trayView; // v2.0: auto-collapse while sim/PDU panel open
    String pickerCat="路由器"; String homeSection="最近项目";
    String undoJson=null,undoLabel=""; LinearLayout pduPanel;
    boolean compact=true; long undoUntil=0; View undoPill;
    float uiFontScale=1.0f; // font scale pref
    FrameLayout drawerOverlay; LinearLayout drawerPanel; View drawerScrim;
    boolean drawerOpen=false; float drawerDownX=0,drawerDownY=0; boolean drawerDragging=false;
    // v2.3 AI (YuPy-style): providers/sessions/permission/system prompt
    ArrayList<AiCore.Provider> aiProviders=new ArrayList<AiCore.Provider>();
    ArrayList<AiCore.Session> aiSessions=new ArrayList<AiCore.Session>();
    String aiSessionId="main",aiPermLevel="ask",aiSystemPrompt="";
    java.util.HashSet<String> aiAlways=new java.util.HashSet<String>();
    java.util.HashSet<String> aiToolOff=new java.util.HashSet<String>();
    ArrayList<String[]> aiExtServers=new ArrayList<String[]>(); // name|url|toolsJson
    boolean aiBusy=false,aiStop=false;
    // v2.9.6: tool execution must never switch/rebuild the current
    // page (self-check jumping away interrupted the AI dialogue).
    boolean toolNavGuard=false;
    boolean aiToolNavAway=false; int aiSavedScrollY=0;
    final AiCore.NavSession aiNav=new AiCore.NavSession();
    final java.util.HashSet<AlertDialog> openDialogs=new java.util.HashSet<AlertDialog>(); HttpURLConnection aiConn=null;
    String aiStatus="",aiCanContinue=""; long aiLoopStartAt=0;
    // v2.9.7 realtime chat persistence: live streaming segment is
    // updated + atomically saved as tokens arrive (throttled)
    final Object aiSaveLock=new Object();
    AiCore.Seg aiLiveSeg=null; long aiChatSavedAt=0;
    LinearLayout aiMsgBox=null; ScrollView aiScroll=null; TextView aiLiveView=null;
    int aiRenderLimit=AiCore.RENDER_WINDOW; boolean aiLoadingEarlier=false;
    boolean aiStateLoaded=false; int aiUsageCacheKey=-1; int[] aiUsageCache=null;
    // v2.7 live thinking timer + live markdown box
    TextView aiLiveThink=null,aiLiveThinkBody=null;
    LinearLayout aiLiveMd=null; long aiThinkStartAt=0;
    boolean aiLiveThinkOpen=false;
    Handler aiTick=new Handler(Looper.getMainLooper());
    Runnable aiTickTask=new Runnable(){public void run(){
        if(aiBusy&&aiLiveThink!=null){
            aiLiveThink.setText((aiStatus.length()>0?aiStatus:"思考中")+" "
                +Md.fmtThink(System.currentTimeMillis()-aiThinkStartAt));
            if(aiSpeedRow!=null&&aiStreamStartAt>0){
                double sec=Math.max(0.1,(System.currentTimeMillis()
                    -aiStreamStartAt)/1000.0);
                int toks=(int)Math.ceil(aiStreamChars/1.6);
                aiSpeedRow.setText("◔ "+aiLiveSteps+" 步 · "
                    +String.format(java.util.Locale.US,"%.1f",toks/sec)
                    +" tok/s（估算）· 上下文 —");}
            aiTick.postDelayed(this,100);
        }}};
    String aiPendingContext="";
    // v2.7.1 drafts: input text survives page rebuilds/streaming/toggles
    Drafts drafts=new Drafts();
    // draft scope: device/entity identity, so switching device/page
    // never shares an input (PC2 must not show PC1's IP draft)
    String draftScope="";
    String devScope(Device d){return d==null?"":"dev"+d.id+":"+d.name;}
    EditText aiInput=null; String aiInputSession=""; boolean aiInputFocused=false;
    void saveDrafts(){getSharedPreferences("yutracer",MODE_PRIVATE).edit()
        .putString("drafts",drafts.toJson()).apply();}
    void captureAiDraft(){
        if(aiInput!=null)aiInputFocused=aiInput.hasFocus();
        if(aiInput!=null&&aiInputSession.length()>0){
            drafts.put("ai:"+aiInputSession,aiInput.getText().toString(),
                aiInput.getSelectionStart(),aiInput.getSelectionEnd());
            saveDrafts();}}
    // bind any EditText to the draft store: restore + write back per keystroke
    void bindDraft(final EditText e,final String key){
        Drafts.Draft d=drafts.get(key);
        if(d!=null){e.setText(d.text);
            try{e.setSelection(d.selS,d.selE);}catch(Exception ignore){}}
        e.addTextChangedListener(new android.text.TextWatcher(){
            public void beforeTextChanged(CharSequence c,int a,int b,int n){}
            public void onTextChanged(CharSequence c,int a,int b,int n){}
            public void afterTextChanged(android.text.Editable ed){
                drafts.put(key,ed.toString(),e.getSelectionStart(),
                    e.getSelectionEnd());saveDrafts();}});}
    // v2.4 YuPy-aligned extras
    ArrayList<AiExt.Ext> aiExts=new ArrayList<AiExt.Ext>();
    ArrayList<AiExt.Assistant> aiAssistants=new ArrayList<AiExt.Assistant>();
    String aiAssistantId="",aiThinking="medium",aiQuote="",aiAttach="";
    String aiAttachUri="",aiAttachText="";
    android.speech.tts.TextToSpeech aiTts=null;
    long aiStreamStartAt=0;int aiStreamChars=0;int aiLiveSteps=1;
    boolean aiWeb=false; int aiKeep=AiExt.KEEP_ALL;
    String aiWebProvider="bing"; boolean aiNotifyDone=false,aiShowTokenRow=true;
    java.util.HashMap<String,String> aiPermCat=new java.util.HashMap<String,String>();
    ArrayList<String> aiToolLog=new ArrayList<String>();

    protected void onCreate(Bundle b){
        super.onCreate(b);
        final Thread.UncaughtExceptionHandler prev=
            Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((t,e)->{
            try{StringBuilder sb=new StringBuilder();
                sb.append(new java.util.Date()).append(" ").append(t.getName()).append("\n");
                Throwable x=e;int d=0;
                while(x!=null&&d++<3){sb.append(x).append("\n");
                    for(StackTraceElement el:x.getStackTrace()){
                        sb.append("  at ").append(el).append("\n");
                        if(sb.length()>6000)break;}
                    x=x.getCause();}
                try{saveAiChat();}catch(Exception ignore){}
                getSharedPreferences("yutracer",MODE_PRIVATE).edit()
                    .putString("crashLog",sb.toString()).commit();
            }catch(Exception ignore){}
            if(prev!=null)prev.uncaughtException(t,e);
        });
        SharedPreferences prefs=getSharedPreferences("yutracer",MODE_PRIVATE);
        themeMode=prefs.getString("theme","system");
        optPortLabels=prefs.getBoolean("optPortLabels",true);
        optNameLabels=prefs.getBoolean("optNameLabels",true);
        optModelLabels=prefs.getBoolean("optModelLabels",true);
        optUndoDelete=prefs.getBoolean("optUndoDelete",true);
        simSpeed=prefs.getFloat("simSpeed",1.0f);
        compact=prefs.getBoolean("densityCompact",true);
        uiFontScale=prefs.getFloat("uiFontScale",1.0f);
        optAutoPort=prefs.getBoolean("optAutoPort",false);
        loadAiState();
        applyTheme();
        project=loadAutosave();
        if(project==null){project=new Project();project.name="我的第一个拓扑";
            Device sw=project.add(DevType.SWITCH,400,260);
            Device a=project.add(DevType.PC,170,520),c=project.add(DevType.PC,630,520);
            Labs.pcIp(a,"192.168.1.1","","");Labs.pcIp(c,"192.168.1.2","","");
            Labs.link(project,a,"FastEthernet0",sw,"FastEthernet0/1");
            Labs.link(project,c,"FastEthernet0",sw,"FastEthernet0/2");}
        showCanvas(); // canvas-first: workspace is home
    }
    protected void onPause(){super.onPause();captureAiDraft();autosave();
        if(aiStateLoaded)saveAiState();} // chat already realtime; belt+braces
    void applyTheme(){
        boolean sysDark=(getResources().getConfiguration().uiMode&Configuration.UI_MODE_NIGHT_MASK)
            ==Configuration.UI_MODE_NIGHT_YES;
        dark=themeMode.equals("dark")||(themeMode.equals("system")&&sysDark);
        // v1.6 design tokens: spacing 4/8/12/16, radius 8/12/16/20,
        // type 17/15/14/12 (min 11), hairline borders, tonal surfaces
        // v2.3 YuPy tokens: clean light shell, white surfaces, soft
        // grey-blue accent; dark = layered blue-grey whole app.
        // v2.5 exact YuPy Ui.setPalette numbers (light/dark)
        if(dark){bg=0xFF0E1219;surface=0xFF171E29;surface2=0xFF1D2F4D;text=0xFFF2F5FA;muted=0xFFA7B4C6;
            border=0xFF273243;accent=0xFF4C9AFF;accentFill=0xFF1F74D6;accentSoft=0xFF1D2F4D;workspace=0xFF121822;grid=0xFF212C3D;
            danger=0xFFFF8589;success=0xFF45D69A;warn=0xFFFFB224;}
        else{bg=0xFFF4F6F9;surface=0xFFFFFFFF;surface2=0xFFEAF2FE;text=0xFF1B2430;muted=0xFF5A6575;
            border=0xFFE3E9F2;accent=0xFF1B66D6;accentFill=0xFF1B66D6;accentSoft=0xFFEAF2FE;workspace=0xFFFFFFFF;grid=0xFFE3E9F2;
            danger=0xFFC81E1E;success=0xFF177245;warn=0xFF8A5A00;}
        onAccent=0xFFFFFFFF;
        Icons.density=getResources().getDisplayMetrics().density;
        getWindow().setStatusBarColor(surface);
        getWindow().setNavigationBarColor(surface);
        int flags=dark?0:(View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
            |View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);
        getWindow().getDecorView().setSystemUiVisibility(flags);
    }
    int dp(float v){return (int)(v*getResources().getDisplayMetrics().density+0.5f);}
    // v3.0.0 one radius token set (UiTokens): every surface and
    // control is RADIUS; only true circles use roundPill, sheets
    // and drawers use their outer-corner helpers below.
    GradientDrawable round(int color,int radius,int strokeColor){
        GradientDrawable g=new GradientDrawable();g.setColor(color);
        g.setCornerRadius(dp(UiTokens.radiusFor(radius)));
        if(strokeColor!=0)g.setStroke(dp(1),strokeColor);return g;}
    GradientDrawable roundPill(int color,int strokeColor){
        GradientDrawable g=new GradientDrawable();g.setColor(color);
        g.setCornerRadius(dp(UiTokens.RADIUS_PILL));
        if(strokeColor!=0)g.setStroke(dp(1),strokeColor);return g;}
    GradientDrawable sheetBg(){
        GradientDrawable g=new GradientDrawable();g.setColor(surface);
        int r=dp(UiTokens.RADIUS_SHEET);
        g.setCornerRadii(new float[]{r,r,r,r,0,0,0,0});return g;}
    GradientDrawable drawerBg(){
        GradientDrawable g=new GradientDrawable();g.setColor(surface);
        int r=dp(UiTokens.RADIUS_DRAWER);
        g.setCornerRadii(new float[]{0,0,r,r,r,r,0,0});return g;}
    // Flat list surface: transparent fill + bottom hairline, so
    // consecutive sections read as one list, never stacked cards.
    Drawable flatBg(){
        GradientDrawable fill=new GradientDrawable();
        fill.setColor(Color.TRANSPARENT);
        GradientDrawable line=new GradientDrawable();
        line.setColor(border);
        LayerDrawable ld=new LayerDrawable(
            new Drawable[]{fill,line});
        ld.setLayerInset(1,dp(16),0,0,0);
        ld.setLayerGravity(1,Gravity.BOTTOM);
        ld.setLayerHeight(1,Math.max(1,dp(1)));
        return ld;}
    // thinking: weak tint + 3dp left accent line (text form)
    Drawable thinkBg(){
        GradientDrawable base=new GradientDrawable();
        base.setColor(accentSoft);
        GradientDrawable line=new GradientDrawable();line.setColor(accent);
        LayerDrawable ld=new LayerDrawable(new Drawable[]{base,line});
        ld.setLayerGravity(1,Gravity.LEFT);
        ld.setLayerWidth(1,dp(3));
        return ld;}
    // v3.0.1 tap a word (device/interface/IP/command) in a text
    // surface: every same token highlights; tap again clears.
    // Applied to manual syntax/example + mono config/info text.
    void tapHighlight(final TextView tv){
        final String[] cur={""};
        tv.setOnTouchListener((v,ev)->{
            if(ev.getAction()!=android.view.MotionEvent.ACTION_UP)
                return false;
            if(tv.getSelectionStart()!=tv.getSelectionEnd())return false;
            android.text.Layout lay=tv.getLayout();if(lay==null)return false;
            int line=lay.getLineForVertical((int)ev.getY()
                -tv.getTotalPaddingTop()+tv.getScrollY());
            int off=lay.getOffsetForHorizontal(line,ev.getX()
                -tv.getTotalPaddingLeft()+tv.getScrollX());
            String plain=tv.getText().toString();
            String tok=AiExt.tokenAt(plain,off);
            if(tok.length()==0||tok.equals(cur[0])){
                cur[0]="";tv.setText(plain);return true;}
            cur[0]=tok;
            android.text.SpannableString ss=
                new android.text.SpannableString(plain);
            for(int[] rg:AiExt.highlightRanges(plain,tok))
                ss.setSpan(new android.text.style.BackgroundColorSpan(
                    dark?0xFF7A5A00:0xFFFFE58A),rg[0],rg[1],33);
            tv.setText(ss);return true;});
    }
    Drawable flatTint(int color){
        return round(color,UiTokens.RADIUS,0);}
    GradientDrawable barBg(){ // YuPy shell: flat white/dark surface
        GradientDrawable g=new GradientDrawable();g.setColor(surface);return g;}
    RippleDrawable circleRipple(){
        return new RippleDrawable(ColorStateList.valueOf(accentSoft),null,roundPill(0xFFFFFFFF,0));}
    TextView tv(String s,float sp,int color,boolean bold){
        TextView t=new TextView(this);t.setText(s);float fs=UiTokens.fontFor(sp)*uiFontScale;
        if(sp<=16)fs=Math.min(16f,fs);
        t.setTextSize(Math.max(11f,fs));t.setTextColor(color);
        if(bold)t.setTypeface(Typeface.DEFAULT_BOLD);t.setLineSpacing(0,1.15f);
        t.setIncludeFontPadding(false);return t;}
    float screenDpW(){return getResources().getDisplayMetrics().widthPixels
        /getResources().getDisplayMetrics().density;}
    // Whole-page text adaptation: equal-width labels shrink only to
    // the 11sp floor, then wrap; never ellipsize a control/title.
    TextView fitLabel(TextView t,float availDp){
        return fitLabelFloor(t,availDp,11f);}
    TextView fitLabelFloor(TextView t,float availDp,float floorSp){
        t.setEllipsize(null);
        float den=getResources().getDisplayMetrics().density;
        float scaled=getResources().getDisplayMetrics().scaledDensity;
        float tw=t.getPaint().measureText(t.getText().toString())/den;
        if(tw>availDp&&tw>0){
            float cur=t.getTextSize()/scaled;
            float fs=getResources().getConfiguration().fontScale;
            float effFloor=floorSp;
            float next=Math.max(effFloor,cur*availDp/tw);
            t.setTextSize(next);
            tw=t.getPaint().measureText(t.getText().toString())/den;}
        if(tw>availDp){t.setSingleLine(false);t.setMaxLines(2);}
        return t;}
    TextView wrapLabel(TextView t,int lines){
        t.setEllipsize(null);t.setSingleLine(false);t.setMaxLines(lines);
        return t;}
    Button btn(String s,boolean primary){ // YuPy Ui.button exact
        Button b=new Button(this);b.setText(s);b.setTextSize(Math.max(11f,Math.min(16f,14*uiFontScale)));b.setAllCaps(false);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setSingleLine(false);b.setMaxLines(2);b.setEllipsize(null);
        b.setMinWidth(0);b.setMinimumWidth(0);
        b.setTextColor(primary?onAccent:(dark?0xFFA8CCFF:0xFF1756C4));
        GradientDrawable base=round(primary?accentFill:accentSoft,12,0);
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(primary?0x33FFFFFF:accentSoft),base,round(0xFFFFFFFF,12,0)));
        b.setPadding(dp(8),0,dp(8),0);b.setMinimumHeight(dp(40));
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(dp(2),dp(2),dp(2),dp(2));
        b.setLayoutParams(lp);return b;}
    // compact toolbar button (PT top bar), no giant pill
    Button toolBtn(String s,boolean primary){
        Button b=btn(s,primary);b.setTextSize(Math.max(11f,13*uiFontScale));
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,dp(40));lp.setMargins(dp(2),0,dp(2),0);
        b.setLayoutParams(lp);b.setPadding(dp(10),0,dp(10),0);b.setMinWidth(dp(44));return b;}
    // add button with equal weight so a row always fits phone width
    void addWeighted(LinearLayout row,Button b){addWeighted(row,b,40);}
    void addWeighted(LinearLayout row,Button b,int heightDp){
        // equal-width cells must never truncate: shrink padding/font
        // by label length (360dp: 4 cells = 78dp, 4 chars at 13sp fits)
        int len=b.getText().toString().length();
        b.setPadding(dp(4),0,dp(4),0);
        if(len>=5)b.setTextSize(12f*uiFontScale);
        else if(len>=4)b.setTextSize(12.5f*uiFontScale);
        b.setEllipsize(null);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(heightDp),1);
        lp.setMargins(dp(2),dp(2),dp(2),dp(2));b.setLayoutParams(lp);row.addView(b);}
    // One switch style: checked = theme accent, off = grey track.
    Switch styledSwitch(){
        Switch sw=new Switch(this);sw.setMinimumHeight(dp(40));
        int[][] st={{android.R.attr.state_checked},{}};
        sw.setThumbTintList(new ColorStateList(st,
            new int[]{0xFFFFFFFF,0xFFFFFFFF}));
        sw.setTrackTintList(new ColorStateList(st,
            new int[]{accentFill,dark?0xFF64748C:0xFF64748C}));
        return sw;}
    View divider(){View v=new View(this);v.setBackgroundColor(border);
        v.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,dp(1)));return v;}
    View spacerW(int w){View v=new View(this);
        v.setLayoutParams(new LinearLayout.LayoutParams(dp(w),1));return v;}
    EditText input(String hint,String value){
        EditText e=new EditText(this);e.setHint(hint);e.setText(value);e.setTextSize(Math.max(11f,Math.min(16f,14*uiFontScale)));
        // draft-bound: rebuilds/tab switches never eat typed text.
        // key = page|hint|initial value, so a saved form (new value)
        // starts clean while an unsaved one restores. Secrets excluded.
        String hl0=hint.toLowerCase();
        if(hint.indexOf("密钥")<0&&hint.indexOf("密码")<0
            &&!hint.startsWith("sk-")&&!hint.startsWith("搜索")
            &&hl0.indexOf("secret")<0&&hl0.indexOf("token")<0
            &&hl0.indexOf("api key")<0)
            bindDraft(e,"in2:"+draftScope+"|"+page+"|"+hint+"|"+value);
        e.setTextColor(text);e.setHintTextColor(dark?0xFFA7B4C6:0xFF5F6B7A);e.setSingleLine(true);
        e.setIncludeFontPadding(false);
        String hl=hint.toLowerCase();
        if(hint.contains("密码"))
            e.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                |android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        else if(hl.contains("http")||hl.contains("url")||hint.contains("地址（Base"))
            e.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                |android.text.InputType.TYPE_TEXT_VARIATION_URI);
        else if(hint.contains("邮箱")||hl.contains("mail"))
            e.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                |android.text.InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        else if(hint.startsWith("如 192")||hint.startsWith("如 255")
                ||hint.contains("IP")||hint.contains("掩码"))
            e.setInputType(android.text.InputType.TYPE_CLASS_NUMBER
                |android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL);
        e.setBackground(round(surface,12,border));
        e.setOnFocusChangeListener((v,has)->e.setBackground(
            round(surface,12,has?accent:border)));
        e.setPadding(dp(12),0,dp(12),0);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,dp(40));lp.setMargins(0,0,0,0);
        e.setLayoutParams(lp);return e;}
    EditText multiInput(EditText e,int lines){
        e.setSingleLine(false);e.setMinLines(lines);e.setMaxLines(8);
        e.setGravity(Gravity.TOP|Gravity.START);
        e.setPadding(dp(12),dp(9),dp(12),dp(9));
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT);
        e.setLayoutParams(lp);return e;}
    LinearLayout col(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
    LinearLayout row(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);return l;}
    // v1.7 flat section (no card): plain band + hairline separation
    // v3.0.0 flat section (was card): full-width, hairline below,
    // group title + flat rows inside. Name kept for call sites.
    LinearLayout card(){
        LinearLayout l=col();l.setBackground(flatBg());
        l.setPadding(dp(14),dp(6),dp(14),dp(6));
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0,0,0,0);l.setLayoutParams(lp);return l;}
    TextView groupTitle(String label){
        TextView t=tv(label,12,accent,true);
        t.setPadding(dp(2),dp(4),0,dp(2));return t;}
    View topBar(String title,String backPage,View... actions){
        LinearLayout wrap=col();
        LinearLayout bar=row();bar.setBackgroundColor(surface);
        bar.setPadding(dp(4),dp(4),dp(4),dp(4));
        bar.setMinimumHeight(dp(UiTokens.TOPBAR_DP));
        if(backPage!=null){
            ToolIconView back=new ToolIconView(this,"back",dark,text);
            back.setContentDescription("返回");
            back.setLayoutParams(new LinearLayout.LayoutParams(dp(40),dp(40)));
            back.setBackground(new RippleDrawable(ColorStateList.valueOf(accentSoft),null,roundPill(0xFFFFFFFF,0)));
            back.setOnClickListener(v->go(backPage));bar.addView(back);}
        TextView t=tv(title,UiTokens.TITLE_SP,text,true);
        t.setSingleLine(true);t.setEllipsize(null);
        fitLabelFloor(t,Math.max(120,screenDpW()-150-actions.length*44),12f);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,1);
        lp.setMargins(dp(6),0,dp(6),0);t.setLayoutParams(lp);bar.addView(t);
        for(View a:actions)bar.addView(a);
        wrap.addView(bar);wrap.addView(divider());
        return wrap;
    }
    String lastAnimPage="";
    boolean animOff(){
        try{return android.provider.Settings.Global.getFloat(
            getContentResolver(),
            android.provider.Settings.Global.ANIMATOR_DURATION_SCALE,1f)==0f;
        }catch(Exception e){return false;}}
    // unified motion: 200ms decelerate fade+rise for pages,
    // 220ms slide-up for bottom sheets; system animator-off respected.
    void animPageIn(View content){
        if(animOff()||page.equals(lastAnimPage))return;
        content.setAlpha(0f);content.setTranslationY(dp(10));
        content.animate().alpha(1f).translationY(0).setDuration(200)
            .setInterpolator(new android.view.animation.DecelerateInterpolator())
            .start();}
    void animSheetIn(View box){
        if(animOff())return;
        box.setAlpha(0.6f);box.setTranslationY(dp(48));
        box.animate().alpha(1f).translationY(0).setDuration(220)
            .setInterpolator(new android.view.animation.DecelerateInterpolator())
            .start();}
    int lastBottomInsetPx=0;
    void setRoot(View content){
        if(toolNavGuard)return; // tool must not rebuild current page
        drawerOverlay=null;drawerPanel=null;drawerScrim=null;drawerOpen=false;
        FrameLayout root=new FrameLayout(this);root.setBackgroundColor(bg);
        root.addView(content,new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT));
        // Safe area: keep bottom bars/inputs above gesture/nav bar
        // and keyboard. Status bar inset is already applied by decor.
        root.setPadding(0,0,0,lastBottomInsetPx+dp(6));
        root.setOnApplyWindowInsetsListener((v,insets)->{
            int nav=insets.getSystemWindowInsetBottom();
            int ime=0;
            if(android.os.Build.VERSION.SDK_INT>=30)
                ime=insets.getInsets(
                    android.view.WindowInsets.Type.ime()).bottom;
            int bottom=Math.max(nav,ime);
            if(bottom!=lastBottomInsetPx){
                lastBottomInsetPx=bottom;
                v.setPadding(0,0,0,bottom+dp(6));}
            return insets;});
        setContentView(root);root.requestApplyInsets();
        animPageIn(content);lastAnimPage=page;}
    final java.util.HashMap<String,Integer> scrollPos=
        new java.util.HashMap<String,Integer>();
    ScrollView scroll(View inner){
        ScrollView s=new ScrollView(this);s.setFillViewport(true);
        s.setVerticalScrollBarEnabled(true);s.setScrollbarFadingEnabled(true);
        s.addView(inner);
        // keep list position across same-page rebuilds (settings
        // switches, model select, manual category chips)
        final String key=page+"|"+draftScope;
        Integer y=scrollPos.get(key);
        if(y!=null&&y>0)s.post(()->s.scrollTo(0,y));
        s.getViewTreeObserver().addOnScrollChangedListener(
            ()->scrollPos.put(key,s.getScrollY()));
        return s;}
    // Horizontal scroller that really flings: child must be wrap_content
    // width (never weighted/MATCH_PARENT, which kills horizontal scroll).
    HorizontalScrollView hScroll(View inner){
        HorizontalScrollView h=new HorizontalScrollView(this);
        h.setHorizontalScrollBarEnabled(false);
        h.setHorizontalFadingEdgeEnabled(true);h.setFadingEdgeLength(dp(28));
        h.addView(inner);return h;}
    View notifyBar=null;
    // v3.0.0: every transient message (success / completion /
    // error / warning) is ONE flat line pinned above the bottom
    // edge — icon + text + hairline, auto-clears, tap dismisses.
    // No popup toast, no big error card. Canvas hint bar mirrors it.
    void notify(String s){
        if(toolNavGuard){statusMsg=s;return;}
        boolean bad=s.contains("失败")||s.contains("错误")
            ||s.contains("应为")||s.contains("不存在")
            ||s.contains("已存在")||s.contains("没有空闲")
            ||s.contains("没有可撤销")||s.contains("至少保留")
            ||s.contains("剪贴板为空")||s.contains("没有可用的")
            ||s.contains("警告")||s.contains("请先");
        statusMsg=s;statusUntil=System.currentTimeMillis()+3200;
        refreshHint();
        try{
            ViewGroup content=(ViewGroup)findViewById(android.R.id.content);
            if(content==null||content.getChildCount()==0)return;
            FrameLayout root=(FrameLayout)content.getChildAt(0);
            if(notifyBar!=null&&notifyBar.getParent()!=null)
                ((ViewGroup)notifyBar.getParent()).removeView(notifyBar);
            LinearLayout bar=row();
            bar.setBackgroundColor(surface);
            bar.setPadding(dp(14),dp(6),dp(8),dp(6));
            bar.setMinimumHeight(dp(44));
            bar.setElevation(dp(8));
            ToolIconView iv=new ToolIconView(this,
                bad?"warning":"info",dark,bad?danger:accent);
            iv.setLayoutParams(new LinearLayout.LayoutParams(dp(20),dp(20)));
            bar.addView(iv);bar.addView(spacerW(8));
            TextView t=tv(s,12.5f,text,false);
            t.setMaxLines(4);t.setEllipsize(null);
            t.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT,1));
            bar.addView(t);
            ToolIconView x=new ToolIconView(this,"close",dark,muted);
            x.setLayoutParams(new LinearLayout.LayoutParams(dp(40),dp(40)));
            bar.addView(x);
            LinearLayout wrap=col();wrap.addView(divider());wrap.addView(bar);
            FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,Gravity.BOTTOM);
            notifyBar=wrap;root.addView(wrap,lp);
            Runnable dismiss=()->{
                if(notifyBar==wrap&&wrap.getParent()!=null)
                    ((ViewGroup)wrap.getParent()).removeView(wrap);
                if(notifyBar==wrap)notifyBar=null;};
            x.setOnClickListener(v->dismiss.run());
            bar.setOnClickListener(v->dismiss.run());
            animHandler.postDelayed(dismiss,bad?4200:3000);
        }catch(Exception ignore){}
        animHandler.postDelayed(()->{if(System.currentTimeMillis()>=statusUntil){
            statusMsg="";refreshHint();}},3300);
    }
    void go(String p){
        if(toolNavGuard)return; // tools never navigate
        if(p.equals("home"))showCanvas();else if(p.equals("canvas"))showCanvas();
        else if(p.equals("labs"))showLabs();else if(p.equals("settings"))showSettings();
        else if(p.equals("settingscat"))showSettingsCat(settingsCat);
        else if(p.equals("projects"))showProjects();
        else if(p.equals("physical"))showPhysical();
        else if(p.equals("picker"))showDevicePicker();
        else if(p.equals("activity"))showActivity();
        else if(p.equals("ai"))showAiChat("");
        else if(p.equals("aiproviders"))showAiProviders();
        else if(p.equals("aiperm"))showAiPerm();
        else if(p.equals("aisystem"))showAiSystem();
        else if(p.equals("aimcp"))showAiMcp();
        else if(p.equals("aiext"))showAiExtensions("quick");
        else if(p.equals("aiassist"))showAiAssistants();
        else if(p.equals("aiusage"))showAiUsage();
        else if(p.equals("aitoollog"))showToolLog();
        else if(p.equals("aihistory"))showAiHistory();
        else if(p.equals("aitools"))showAiTools();
        else showCanvas();}
    public void onConfigurationChanged(android.content.res.Configuration cfg){
        super.onConfigurationChanged(cfg);
        if(!themeMode.equals("system"))return;
        boolean wasDark=dark;applyTheme();
        if(wasDark!=dark&&!page.equals("ai"))go(page);}
    public void onBackPressed(){
        if(aiHistOverlay!=null){closeAiHistory();return;}
        if(drawerOpen){closeDrawer();return;}
        // sheets/dialogs dismiss themselves on back first (AlertDialog)
        if(page.equals("physical"))showCanvas();
        else if(page.equals("canvas"))confirmExit();
        else if(page.equals("labs")||page.equals("settings")||page.equals("projects")
            ||page.equals("home"))showCanvas();
        else if(page.equals("device")||page.equals("picker"))showCanvas();
        else if(page.equals("mail")||page.equals("ftp")||page.equals("wifi")
            ||page.equals("traffic")||page.equals("aaa")||page.equals("textedit")
            ||page.equals("pcterm")||page.equals("pcconfig")||page.equals("browser")){
            if(pcDev!=null){devTab="桌面";showDevice(pcDev);}else showCanvas();}
        else if(page.equals("serverconfig")||page.equals("wificonfig")){
            if(dialogDev!=null)showDevice(dialogDev);else showCanvas();}
        else if(page.equals("manual"))showCanvas();
        else if(page.equals("activity"))showLabs();
        else if(page.equals("labdetail"))showLabs();
        else if(page.equals("ai"))showCanvas();
        else if(page.equals("aiprovider"))showAiProviders();
        else if(page.equals("aihistory"))showAiChat("");
        else if(page.equals("settingscat"))showSettings();
        else if(page.equals("aiproviders"))showSettingsCat("aiprovider");
        else if(page.equals("aiassist")||page.equals("aisystem"))
            showSettingsCat("aichat");
        else if(page.equals("aiext")||page.equals("aimcp"))
            showSettingsCat("aiextmcp");
        else if(page.equals("aiperm")||page.equals("aitools"))
            showSettingsCat("aipermcat");
        else if(page.equals("aiusage"))showSettingsCat("data");
        else if(page.equals("aitoollog"))showAiPerm();
        else if(page.equals("selfcheck"))showSettingsCat("about");
        else showCanvas();
    }
    public boolean dispatchTouchEvent(MotionEvent e){
        if(aiHistOverlay!=null&&aiHistPanel!=null){
            float x=e.getX(),y=e.getY();
            if(e.getAction()==MotionEvent.ACTION_DOWN){
                aiHistDownX=x;aiHistDownY=y;aiHistDragging=false;}
            else if(e.getAction()==MotionEvent.ACTION_MOVE){
                float dx=x-aiHistDownX,dy=y-aiHistDownY;
                if(!aiHistDragging&&dx<-dp(18)
                    &&Math.abs(dx)>Math.abs(dy)*1.4f)aiHistDragging=true;
                if(aiHistDragging){
                    float tx=Math.min(0,dx+dp(18));
                    aiHistPanel.setTranslationX(tx);
                    if(aiHistScrim!=null)aiHistScrim.setAlpha(Math.max(0.15f,
                        1f+tx/Math.max(1,aiHistPanel.getWidth())));
                    return true;}}
            else if(e.getAction()==MotionEvent.ACTION_UP
                ||e.getAction()==MotionEvent.ACTION_CANCEL){
                if(aiHistDragging){
                    aiHistDragging=false;
                    if(aiHistPanel.getTranslationX()
                        <-aiHistPanel.getWidth()/3f)closeAiHistory();
                    else{aiHistPanel.animate().translationX(0)
                            .setDuration(180).start();
                        if(aiHistScrim!=null)aiHistScrim.animate()
                            .alpha(1f).setDuration(180).start();}
                    return true;}}
        }
        if(drawerOpen&&drawerPanel!=null){
            float x=e.getX(),y=e.getY();
            if(e.getAction()==MotionEvent.ACTION_DOWN){
                drawerDownX=x;drawerDownY=y;drawerDragging=false;}
            else if(e.getAction()==MotionEvent.ACTION_MOVE){
                float dx=x-drawerDownX,dy=y-drawerDownY;
                if(!drawerDragging&&dx<-dp(18)&&Math.abs(dx)>Math.abs(dy)*1.4f)
                    drawerDragging=true;
                if(drawerDragging){
                    float tx=Math.min(0,dx+dp(18));
                    drawerPanel.setTranslationX(tx);
                    if(drawerScrim!=null)drawerScrim.setAlpha(
                        Math.max(0.15f,1f+tx/Math.max(1,drawerPanel.getWidth())));
                    return true;}}
            else if(e.getAction()==MotionEvent.ACTION_UP
                ||e.getAction()==MotionEvent.ACTION_CANCEL){
                if(drawerDragging){
                    drawerDragging=false;
                    if(drawerPanel.getTranslationX()<-drawerPanel.getWidth()/3f)closeDrawer();
                    else{drawerPanel.animate().translationX(0).setDuration(180).start();
                        if(drawerScrim!=null)drawerScrim.animate().alpha(1f).setDuration(180).start();}
                    return true;}}
        }
        return super.dispatchTouchEvent(e);
    }
    void closeDrawer(){
        if(!drawerOpen||drawerOverlay==null){drawerOpen=false;return;}
        drawerOpen=false;
        final FrameLayout ov=drawerOverlay;final LinearLayout panel=drawerPanel;
        final View scrim=drawerScrim;
        drawerOverlay=null;drawerPanel=null;drawerScrim=null;
        if(scrim!=null)scrim.animate().alpha(0f).setDuration(200).start();
        if(panel!=null)panel.animate().translationX(-panel.getWidth()).setDuration(220)
            .withEndAction(()->{ViewGroup par=(ViewGroup)ov.getParent();
                if(par!=null)par.removeView(ov);}).start();
        else{ViewGroup par=(ViewGroup)ov.getParent();if(par!=null)par.removeView(ov);}
    }
    // ---------- persistence ----------
    File autosaveFile(){return new File(getFilesDir(),"autosave.json");}
    void autosave(){try{writeFile(autosaveFile(),Json.projectToJson(project));}catch(Exception e){}}
    Project loadAutosave(){try{File f=autosaveFile();if(!f.exists())return null;
        return Json.projectFromJson(readFile(f));}catch(Exception e){return null;}}
    static void writeFile(File f,String s)throws Exception{
        FileOutputStream o=new FileOutputStream(f);o.write(s.getBytes("UTF-8"));o.close();}
    // v2.9.7 atomic write: tmp + fsync + rename (previous kept as
    // .bak), so a kill mid-write never leaves a torn chat file
    static boolean writeFileAtomic(File f,String s){
        try{
            File tmp=new File(f.getParentFile(),f.getName()+".tmp");
            File bak=new File(f.getParentFile(),f.getName()+".bak");
            FileOutputStream o=new FileOutputStream(tmp);
            o.write(s.getBytes("UTF-8"));o.flush();
            try{o.getFD().sync();}catch(Exception ignore){}
            o.close();
            if(f.exists()){bak.delete();f.renameTo(bak);}
            if(tmp.renameTo(f))return true;
            if(bak.exists()&&!f.exists())bak.renameTo(f);
            return false;
        }catch(Exception e){return false;}}
    static String readFile(File f)throws Exception{
        ByteArrayOutputStream b=new ByteArrayOutputStream();FileInputStream i=new FileInputStream(f);
        byte[] buf=new byte[8192];int n;while((n=i.read(buf))>0)b.write(buf,0,n);i.close();
        return new String(b.toByteArray(),"UTF-8");}
    File projectsDir(){File d=new File(getFilesDir(),"projects");d.mkdirs();return d;}
    void touch(){autosave();if(canvas!=null)canvas.invalidate();}

    // ---------- dialogs: one bottom-sheet style everywhere (v2.2) ----
    // handle + title + content + full-width primary button; long text
    // scrolls inside, height wraps content (no giant empty box).
    interface InputCb{void onOk(String s);}
    LinearLayout sheetBox(String title){
        LinearLayout box=col();
        GradientDrawable bgd=sheetBg();
        box.setBackground(bgd);box.setPadding(dp(14),dp(6),dp(14),dp(12));
        View handle=new View(this);handle.setBackground(round(border,2,0));
        LinearLayout.LayoutParams hlp=new LinearLayout.LayoutParams(dp(36),dp(4));
        hlp.gravity=Gravity.CENTER_HORIZONTAL;hlp.setMargins(0,dp(2),0,dp(8));
        handle.setLayoutParams(hlp);box.addView(handle);
        if(title!=null&&title.length()>0){
            TextView t=tv(title,15,text,true);
            fitLabel(t,Math.max(160,screenDpW()-36));
            box.addView(t);}
        return box;
    }
    AlertDialog showSheet(LinearLayout box){
        AlertDialog dlg=new AlertDialog.Builder(this).setView(box).create();
        if(dlg.getWindow()!=null){
            dlg.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            dlg.getWindow().setGravity(Gravity.BOTTOM);
            dlg.show();
            dlg.getWindow().setLayout(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
            animSheetIn(box);
        }else dlg.show();
        trackDialog(dlg);
        return dlg;
    }
    void trackDialog(final AlertDialog dlg){
        openDialogs.add(dlg);
        dlg.setOnDismissListener(d->openDialogs.remove(dlg));}
    // Exit whatever tool page/dialog/drawer is showing before the
    // next navigate (or returning to AI): nothing stacks up.
    void exitToolPage(){
        for(AlertDialog d:new ArrayList<AlertDialog>(openDialogs))
            try{d.dismiss();}catch(Exception ignore){}
        openDialogs.clear();sheetRef[0]=null;
        if(drawerOverlay!=null){ViewGroup par=(ViewGroup)drawerOverlay.getParent();
            if(par!=null)par.removeView(drawerOverlay);}
        drawerOverlay=null;drawerPanel=null;drawerScrim=null;drawerOpen=false;
        View f=getCurrentFocus();if(f!=null)f.clearFocus();}
    Button sheetPrimary(String label){
        Button b=btn(label,true);b.setTextSize(14);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,dp(40));
        lp.setMargins(0,dp(10),0,0);b.setLayoutParams(lp);return b;
    }
    Button sheetSecondary(String label){
        Button b=btn(label,false);b.setTextSize(13.5f);
        // weak filled surface, never bare text against a big block
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(accentSoft),
            round(accentSoft,UiTokens.RADIUS,0),
            round(0xFFFFFFFF,UiTokens.RADIUS,0)));
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,dp(40));
        lp.setMargins(0,dp(4),0,0);b.setLayoutParams(lp);return b;
    }
    // v3.0.1 window buttons: one horizontal row, equal width,
    // primary rightmost, labels auto-fit (never truncated)
    LinearLayout sheetBtnRow(Button... bs){
        LinearLayout r=row();r.setPadding(0,dp(10),0,0);
        for(Button b:bs){
            b.setSingleLine(true);b.setEllipsize(null);
            fitLabel(b,110);
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(
                0,dp(40),1);
            if(r.getChildCount()>0)lp.setMargins(dp(8),0,0,0);
            b.setLayoutParams(lp);r.addView(b);}
        return r;
    }
    TextView sheetMsg(String msg){
        TextView m=tv(msg,13,muted,false);m.setLineSpacing(0,1.4f);
        m.setPadding(0,dp(6),0,0);return m;
    }
    void inputDialog(String title,String hint,String value,InputCb cb){
        LinearLayout box=sheetBox(title);
        String prevScope=draftScope;draftScope=prevScope+"|dlg:"+title;
        EditText e=input(hint,value);draftScope=prevScope;box.addView(e);
        Button ok=sheetPrimary("确定"),cancel=sheetSecondary("取消");
        box.addView(sheetBtnRow(cancel,ok));
        AlertDialog dlg=showSheet(box);
        cancel.setOnClickListener(v->dlg.dismiss());
        ok.setOnClickListener(v->{dlg.dismiss();cb.onOk(e.getText().toString().trim());});
    }
    void confirmDialog(String title,String msg,Runnable ok){
        LinearLayout box=sheetBox(title);
        box.addView(sheetMsg(msg));
        Button okB=sheetPrimary("确定"),cancel=sheetSecondary("取消");
        box.addView(sheetBtnRow(cancel,okB));
        AlertDialog dlg=showSheet(box);
        cancel.setOnClickListener(v->dlg.dismiss());
        okB.setOnClickListener(v->{dlg.dismiss();ok.run();});
    }
    void infoDialog(String title,String msg){
        LinearLayout box=sheetBox(title);
        // mostly-ASCII output (inspect/PDU/subnet) keeps monospace;
        // prose (help/about) reads in proportional 13.5/1.5
        int ascii=0,total=0;
        for(char c:msg.toCharArray()){if(c>' '){total++;if(c<128)ascii++;}}
        boolean mono=total>0&&ascii*10>total*7;
        TextView m=tv(msg,mono?12.5f:13.5f,text,false);
        if(mono)m.setTypeface(Typeface.MONOSPACE);
        m.setLineSpacing(0,1.4f);m.setPadding(0,dp(6),0,0);
        m.setTextIsSelectable(true);if(mono)tapHighlight(m);
        ScrollView sv=new ScrollView(this);sv.addView(m);
        // wrap content height, cap scroll area at 62% screen (v2.2 sheet)
        int lines=0;
        for(String ln:msg.split("\n",-1))
            lines+=Math.max(1,(ln.length()+(mono?25:23))/(mono?26:24));
        int maxH=(int)(getResources().getDisplayMetrics().heightPixels*0.62f);
        int contentH=dp(12)+lines*dp(18);
        sv.setLayoutParams(new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,Math.min(contentH,maxH)));
        box.addView(sv);
        Button ok=sheetPrimary("知道了");box.addView(ok);
        AlertDialog dlg=showSheet(box);
        ok.setOnClickListener(v->dlg.dismiss());
    }
    // ---- categorized compact bottom sheet (v1.7): header + meta, file
    // icon grid, two-column compact rows, disabled greyed, max 75% ----
    final AlertDialog[] sheetRef=new AlertDialog[1];
    TextView sheetSec(String s){
        TextView t=tv(s,11,muted,true);t.setPadding(dp(2),dp(10),0,dp(4));return t;}
    View sheetGridItem(String icon,String label,boolean en,final Runnable a){
        LinearLayout cell=col();cell.setGravity(Gravity.CENTER);
        cell.setPadding(dp(2),dp(6),dp(2),dp(6));
        cell.setMinimumHeight(dp(56));
        cell.setBackground(new RippleDrawable(ColorStateList.valueOf(accentSoft),
            null,round(0xFFFFFFFF,12,0)));
        ToolIconView iv=new ToolIconView(this,icon,dark,en?accent:muted);
        iv.setAlpha(en?1f:0.6f);
        LinearLayout.LayoutParams ivlp=new LinearLayout.LayoutParams(dp(22),dp(22));
        ivlp.gravity=Gravity.CENTER_HORIZONTAL;iv.setLayoutParams(ivlp);
        cell.addView(iv);
        TextView lb=tv(label,11,en?text:muted,false);lb.setSingleLine(true);
        lb.setGravity(Gravity.CENTER);
        lb.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);
        lb.setPadding(0,dp(5),0,0);
        lb.setLayoutParams(new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.WRAP_CONTENT));
        cell.addView(lb);
        cell.setLayoutParams(new LinearLayout.LayoutParams(0,
            ViewGroup.LayoutParams.WRAP_CONTENT,1));
        if(en)cell.setOnClickListener(v->{if(sheetRef[0]!=null)sheetRef[0].dismiss();a.run();});
        return cell;
    }
    View sheetRow(String icon,String label,boolean en,boolean chevron,final Runnable a){
        LinearLayout r=row();r.setMinimumHeight(dp(44));
        r.setPadding(dp(6),0,dp(4),0);
        r.setBackground(new RippleDrawable(ColorStateList.valueOf(accentSoft),
            null,round(0xFFFFFFFF,10,0)));
        ToolIconView iv=new ToolIconView(this,icon,dark,en?accent:muted);
        iv.setAlpha(en?1f:0.6f);
        iv.setLayoutParams(new LinearLayout.LayoutParams(dp(20),dp(20)));
        r.addView(iv);
        TextView lb=tv(label,12.5f,en?text:muted,false);lb.setSingleLine(true);
        lb.setEllipsize(null);
        lb.setPadding(dp(8),0,0,0);
        lb.setLayoutParams(new LinearLayout.LayoutParams(0,
            ViewGroup.LayoutParams.WRAP_CONTENT,1));
        r.addView(lb);
        if(chevron){ToolIconView ch=new ToolIconView(this,"chevron",dark,muted);
            ch.setLayoutParams(new LinearLayout.LayoutParams(dp(UiTokens.CHEVRON_DP),dp(UiTokens.CHEVRON_DP)));
            r.addView(ch);}
        r.setLayoutParams(new LinearLayout.LayoutParams(0,
            ViewGroup.LayoutParams.WRAP_CONTENT,1));
        if(en)r.setOnClickListener(v->{if(sheetRef[0]!=null)sheetRef[0].dismiss();a.run();});
        return r;
    }
    LinearLayout sheetPair(View a,View b){
        LinearLayout r=row();r.addView(a);
        if(b!=null)r.addView(b);
        else{View sp=new View(this);
            sp.setLayoutParams(new LinearLayout.LayoutParams(0,dp(40),1));r.addView(sp);}
        return r;
    }
    LinearLayout sheetGrid(View... cells){
        LinearLayout r=row();
        for(View c:cells)r.addView(c);
        for(int i=cells.length;i<4;i++){View sp=new View(this);
            sp.setLayoutParams(new LinearLayout.LayoutParams(0,dp(56),1));r.addView(sp);}
        return r;
    }
    void showCategorizedSheet(String title,String meta,LinearLayout list){
        LinearLayout box=col();
        GradientDrawable bgd=sheetBg();
        box.setBackground(bgd);box.setPadding(dp(14),dp(6),dp(14),dp(12));
        View handle=new View(this);handle.setBackground(round(border,2,0));
        LinearLayout.LayoutParams hlp=new LinearLayout.LayoutParams(dp(36),dp(4));
        hlp.gravity=Gravity.CENTER_HORIZONTAL;hlp.setMargins(0,dp(2),0,dp(8));
        handle.setLayoutParams(hlp);box.addView(handle);
        LinearLayout head=row();
        LinearLayout ht=col();
        TextView tt=tv(title,15,text,true);tt.setSingleLine(true);
        tt.setEllipsize(null);ht.addView(tt);
        if(meta!=null&&meta.length()>0){
            TextView mt=tv(meta,11.5f,muted,false);mt.setSingleLine(true);
            mt.setEllipsize(null);ht.addView(mt);}
        ht.setLayoutParams(new LinearLayout.LayoutParams(0,
            ViewGroup.LayoutParams.WRAP_CONTENT,1));
        head.addView(ht);
        AlertDialog dlg=new AlertDialog.Builder(this).setView(box).create();
        sheetRef[0]=dlg;trackDialog(dlg);
        ToolIconView close=new ToolIconView(this,"close",dark,muted);
        close.setLayoutParams(new LinearLayout.LayoutParams(dp(40),dp(40)));
        close.setOnClickListener(v->dlg.dismiss());head.addView(close);
        box.addView(head);
        ScrollView sv=scroll(list);
        int maxH=(int)(getResources().getDisplayMetrics().heightPixels*0.75f);
        sv.setLayoutParams(new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.WRAP_CONTENT));
        box.addView(sv);
        if(dlg.getWindow()!=null){
            dlg.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            dlg.getWindow().setGravity(Gravity.BOTTOM);
            dlg.show();
            dlg.getWindow().setLayout(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
            animSheetIn(box);
            box.post(()->{if(box.getHeight()>maxH){
                sv.getLayoutParams().height=maxH;sv.requestLayout();}});
        }else dlg.show();
    }
    // Bottom-sheet menu: grab handle, grouped compact rows (icon space +
    // label + chevron, 48dp), max 70% height, scrollable. Items starting
    // with "§" render as section headers (flattened grouped actions).

    // v2.7 YuPy Ui.showMenu copy: anchored rounded panel r14 pad4,
    // width fit-content cap 220dp, rows = 30dp BLUE_SOFT r8 icon tile
    // + label14/sub12, danger red tile, scale/fade enter.
    void yuMenu(View anchor,String title,String[][] items,Runnable[] acts){
        LinearLayout panel=col();
        panel.setBackground(round(surface,UiTokens.RADIUS,border));
        panel.setPadding(dp(4),dp(4),dp(4),dp(4));
        if(title!=null&&title.length()>0){
            TextView t=tv(title,13,muted,true);t.setSingleLine(true);
            t.setEllipsize(null);
            t.setPadding(dp(10),dp(6),dp(10),dp(2));panel.addView(t);
        }
        LinearLayout list=col();
        final int menuMaxH=(int)(getResources().getDisplayMetrics().heightPixels*0.6f);
        ScrollView sc=new ScrollView(this){
            protected void onMeasure(int w,int h){
                super.onMeasure(w,MeasureSpec.makeMeasureSpec(
                    menuMaxH,MeasureSpec.AT_MOST));}};
        sc.setVerticalScrollBarEnabled(false);sc.addView(list);
        panel.addView(sc);
        int screenW=getResources().getDisplayMetrics().widthPixels;
        Paint paint=new Paint();
        float dens=getResources().getDisplayMetrics().scaledDensity;
        int contentW=dp(150);
        for(String[] it:items){
            paint.setTextSize(14*dens*uiFontScale);
            int w=(int)paint.measureText(it[1]);
            if(it.length>2&&it[2].length()>0){
                paint.setTextSize(12*dens*uiFontScale);
                w=Math.max(w,(int)paint.measureText(it[2]));}
            contentW=Math.max(contentW,w+dp(62));
        }
        int width=Math.min(Math.min(dp(280),screenW-dp(24)),contentW);
        sc.setLayoutParams(new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT));
        PopupWindow popup=new PopupWindow(panel,width,
            ViewGroup.LayoutParams.WRAP_CONTENT,true);
        popup.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        popup.setElevation(dp(10));popup.setOutsideTouchable(true);
        for(int i=0;i<items.length;i++){
            final int idx=i;String[] it=items[i];
            boolean isDanger=it.length>3&&it[3].equals("danger");
            LinearLayout r=row();
            r.setMinimumHeight(dp(44));r.setPadding(dp(6),dp(4),dp(4),dp(4));
            r.setBackground(new RippleDrawable(ColorStateList.valueOf(accentSoft),
                null,round(0xFFFFFFFF,10,0)));
            FrameLayout tile=new FrameLayout(this);
            ToolIconView iv=new ToolIconView(this,it[0],dark,
                isDanger?danger:(dark?0xFFA8CCFF:0xFF1756C4));
            {FrameLayout.LayoutParams tlp1=new FrameLayout.LayoutParams(dp(26),dp(26));tlp1.gravity=Gravity.CENTER;iv.setLayoutParams(tlp1);}
            tile.addView(iv);
            r.addView(tile,new LinearLayout.LayoutParams(dp(26),dp(26)));
            r.addView(spacerW(10));
            LinearLayout tx=col();
            TextView lb=tv(it[1],13.5f,isDanger?danger:text,false);
            lb.setSingleLine(true);
            lb.setEllipsize(null);
            tx.addView(lb);
            if(it.length>2&&it[2].length()>0){
                TextView sb=tv(it[2],11.5f,muted,false);sb.setSingleLine(true);
                sb.setEllipsize(null);
                LinearLayout.LayoutParams sp=new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
                sp.topMargin=dp(2);tx.addView(sb,sp);
            }
            tx.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT,1));
            r.addView(tx);
            r.setOnClickListener(v->{popup.dismiss();
                try{acts[idx].run();}catch(Exception e){}});
            list.addView(r);
        }
        panel.setAlpha(0f);panel.setScaleX(0.96f);panel.setScaleY(0.96f);
        panel.setPivotX(width);panel.setPivotY(0);
        if(anchor!=null){
            int xOff=anchor.getWidth()-width;
            int[] loc=new int[2];anchor.getLocationOnScreen(loc);
            if(loc[0]+xOff<dp(12))xOff=dp(12)-loc[0];
            popup.showAsDropDown(anchor,xOff,dp(4));
        }else popup.showAtLocation(getWindow().getDecorView(),
            Gravity.CENTER,0,0);
        panel.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(170)
            .setInterpolator(new android.view.animation.DecelerateInterpolator())
            .start();
    }
    // YuPy sheetItem: icon tile + label/sub + chevron
    View yuSheetItem(String icon,String label,String sub,Runnable act){
        LinearLayout r=row();r.setMinimumHeight(dp(48));
        r.setPadding(dp(6),dp(4),dp(4),dp(4));
        r.setBackground(new RippleDrawable(ColorStateList.valueOf(accentSoft),
            null,round(0xFFFFFFFF,10,0)));
        FrameLayout tile=new FrameLayout(this);
        ToolIconView iv=new ToolIconView(this,icon,dark,
            dark?0xFFA8CCFF:0xFF1756C4);
        {FrameLayout.LayoutParams tlp2=new FrameLayout.LayoutParams(dp(26),dp(26));tlp2.gravity=Gravity.CENTER;iv.setLayoutParams(tlp2);}
        tile.addView(iv);
        r.addView(tile,new LinearLayout.LayoutParams(dp(26),dp(26)));
        r.addView(spacerW(10));
        LinearLayout tx=col();
        tx.addView(tv(label,13.5f,text,false));
        if(sub!=null&&sub.length()>0){
            TextView sb=tv(sub,12,muted,false);sb.setSingleLine(true);
            sb.setEllipsize(null);
            tx.addView(sb);
        }
        tx.setLayoutParams(new LinearLayout.LayoutParams(0,
            ViewGroup.LayoutParams.WRAP_CONTENT,1));
        r.addView(tx);
        ToolIconView chev=new ToolIconView(this,"chevron",dark,muted);
        chev.setLayoutParams(new LinearLayout.LayoutParams(dp(UiTokens.CHEVRON_DP),dp(UiTokens.CHEVRON_DP)));
        r.addView(chev);
        r.setOnClickListener(v->act.run());
        return r;
    }
    View yuDividerIndent(){
        View v=new View(this);v.setBackgroundColor(border);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,1);
        lp.setMargins(dp(56),0,dp(8),0);v.setLayoutParams(lp);return v;
    }
    // YuPy plusTile: 50dp BLUE_SOFT r14 icon + 13 label under
    View yuPlusTile(String icon,String label,Runnable act){
        LinearLayout tile=col();tile.setGravity(Gravity.CENTER);
        tile.setPadding(0,dp(8),0,dp(8));
        tile.setBackground(new RippleDrawable(ColorStateList.valueOf(accentSoft),
            null,round(0xFFFFFFFF,UiTokens.RADIUS,0)));
        ToolIconView iv=new ToolIconView(this,icon,dark,
            dark?0xFFA8CCFF:0xFF1756C4);
        tile.addView(iv,new LinearLayout.LayoutParams(dp(36),dp(36)));
        TextView t=tv(label,13,text,false);t.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams tp=new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,ViewGroup.LayoutParams.WRAP_CONTENT);
        tp.topMargin=dp(4);tile.addView(t,tp);
        tile.setLayoutParams(new LinearLayout.LayoutParams(0,
            ViewGroup.LayoutParams.WRAP_CONTENT,1));
        tile.setOnClickListener(v->act.run());
        return tile;
    }
    ToolIconView yuIconBtn(String icon){
        ToolIconView iv=new ToolIconView(this,icon,dark,text);
        iv.setLayoutParams(new LinearLayout.LayoutParams(dp(40),dp(40)));
        iv.setBackground(new RippleDrawable(ColorStateList.valueOf(accentSoft),
            null,roundPill(0xFFFFFFFF,0)));
        return iv;
    }
    void menuDialog(String title,String[] items,Runnable[] actions){
        menuDialog(title,items,actions,-1);}
    // Flat text rows + selected state (accent tint, tick, bold):
    // modal choices never render as big capsules.
    void menuDialog(String title,String[] items,Runnable[] actions,
            int selected){
        LinearLayout box=col();
        GradientDrawable bgd=sheetBg();
        box.setBackground(bgd);box.setPadding(dp(14),dp(6),dp(14),dp(12));
        View handle=new View(this);handle.setBackground(round(border,2,0));
        LinearLayout.LayoutParams hlp=new LinearLayout.LayoutParams(dp(36),dp(4));
        hlp.gravity=Gravity.CENTER_HORIZONTAL;hlp.setMargins(0,dp(2),0,dp(10));
        handle.setLayoutParams(hlp);box.addView(handle);
        LinearLayout head=row();
        TextView tt=tv(title,15,text,true);tt.setSingleLine(true);
        tt.setEllipsize(null);
        tt.setLayoutParams(new LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,1));
        head.addView(tt);
        AlertDialog dlg=new AlertDialog.Builder(this).setView(box).create();
        trackDialog(dlg);
        ToolIconView close=new ToolIconView(this,"close",dark,muted);
        close.setLayoutParams(new LinearLayout.LayoutParams(dp(40),dp(40)));
        close.setOnClickListener(v->dlg.dismiss());head.addView(close);
        box.addView(head);
        LinearLayout list=col();
        int actionIdx=0;
        for(int i=0;i<items.length;i++){
            if(items[i].startsWith("§")){
                TextView sec=tv(items[i].substring(1),compact?11:12,muted,true);
                sec.setPadding(dp(4),dp(10),0,dp(2));list.addView(sec);continue;}
            final int idx=actionIdx++;
            boolean sel=idx==selected;
            LinearLayout r=row();r.setMinimumHeight(dp(44));
            r.setPadding(dp(10),0,dp(6),0);
            r.setBackground(sel?flatTint(accentSoft)
                :new RippleDrawable(ColorStateList.valueOf(accentSoft),null,round(0xFFFFFFFF,10,0)));
            TextView lb=tv(items[i],13.5f,sel?accent:text,sel);
            lb.setSingleLine(false);lb.setMaxLines(2);
            lb.setEllipsize(null);
            lb.setLayoutParams(new LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,1));
            r.addView(lb);
            if(sel){ToolIconView tk=new ToolIconView(this,"tick",dark,accent);
                tk.setLayoutParams(new LinearLayout.LayoutParams(dp(20),dp(20)));
                r.addView(tk);}
            r.setOnClickListener(v->{dlg.dismiss();actions[idx].run();});
            list.addView(r);list.addView(divider());
        }
        ScrollView sv=scroll(list);
        int maxH=(int)(getResources().getDisplayMetrics().heightPixels*0.75f);
        sv.setLayoutParams(new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            Math.min(maxH,dp(45)*items.length+dp(12))));
        box.addView(sv);
        if(dlg.getWindow()!=null){
            dlg.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            dlg.getWindow().setGravity(Gravity.BOTTOM);
            dlg.show();
            dlg.getWindow().setLayout(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
            animSheetIn(box);
        }else dlg.show();
    }
    // Left drawer overlay (v1.9): scrim tap / swipe-left / back closes,
    // slide+fade animation. Canvas stays home underneath.
    void showDrawer(){
        if(drawerOpen)return;
        ViewGroup content=(ViewGroup)findViewById(android.R.id.content);
        if(content==null||content.getChildCount()==0)return;
        FrameLayout root=(FrameLayout)content.getChildAt(0);
        drawerOverlay=new FrameLayout(this);
        drawerScrim=new View(this);
        drawerScrim.setBackgroundColor(0x660A1420);
        drawerScrim.setAlpha(0f);
        drawerScrim.setOnClickListener(v->closeDrawer());
        drawerOverlay.addView(drawerScrim,new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.MATCH_PARENT));
        LinearLayout box=col();box.setBackground(drawerBg());
        box.setElevation(dp(16));box.setClipToOutline(true);
        LinearLayout head=col();head.setBackgroundColor(Color.TRANSPARENT);
        head.setPadding(dp(14),dp(12),dp(14),dp(8));
        LinearLayout hrow=row();
        IconView appIcon=new IconView(this,DevType.ROUTER,dark);
        appIcon.setLayoutParams(new LinearLayout.LayoutParams(dp(30),dp(30)));
        hrow.addView(appIcon);
        LinearLayout ht=col();ht.setPadding(dp(10),0,0,0);
        ht.addView(tv("YuTracer",15,text,true));
        TextView sub=tv(project.name+" · "+project.devices.size()+" 台设备 · "
            +project.links.size()+" 条连线",11,muted,false);
        sub.setSingleLine(true);sub.setEllipsize(null);
        ht.addView(sub);hrow.addView(ht);
        head.addView(hrow);box.addView(head);
        LinearLayout navBox=col();navBox.setPadding(0,dp(6),0,dp(2));
        String[][] nav={{"§工作区",""},{"当前画布","topology"},{"最近项目","clock"},{"我的项目","folder"},
            {"课程实验","flask"},{"指令手册","book"},{"§AI",""},{"AI助手","spark"},
            {"§其他",""},{"设置","settings"},{"帮助","help"}};
        for(String[] n:nav){
            if(n[0].startsWith("§")){
                TextView sh=tv(n[0].substring(1),11,muted,true);
                sh.setPadding(dp(14),dp(10),0,dp(2));navBox.addView(sh);continue;}
            boolean cur=n[0].equals("当前画布")&&page.equals("canvas");
            LinearLayout r=row();r.setMinimumHeight(dp(40));
            r.setPadding(0,0,dp(12),0);
            r.setBackground(cur?round(accentSoft,0,0)
                :new RippleDrawable(ColorStateList.valueOf(accentSoft),null,round(0xFFFFFFFF,8,0)));
            View ind=new View(this);
            ind.setBackgroundColor(cur?accent:Color.TRANSPARENT);
            ind.setLayoutParams(new LinearLayout.LayoutParams(dp(3),dp(40)));
            r.addView(ind);
            ToolIconView iv=new ToolIconView(this,n[1],dark,cur?accent:muted);
            LinearLayout.LayoutParams ivlp=new LinearLayout.LayoutParams(dp(20),dp(20));
            ivlp.setMargins(dp(13),0,0,0);iv.setLayoutParams(ivlp);
            r.addView(iv);
            TextView lb=tv(n[0],13,cur?accent:text,cur);lb.setSingleLine(true);
            lb.setPadding(dp(11),0,0,0);
            lb.setLayoutParams(new LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,1));
            r.addView(lb);
            if(cur){View dot=new View(this);dot.setBackground(round(accent,3,0));
                dot.setLayoutParams(new LinearLayout.LayoutParams(dp(6),dp(6)));r.addView(dot);}
            r.setOnClickListener(v->{closeDrawer();
                if(n[0].equals("当前画布")){if(!page.equals("canvas"))showCanvas();}
                else if(n[0].equals("最近项目"))showHome();
                else if(n[0].equals("我的项目"))showProjects();
                else if(n[0].equals("课程实验"))showLabs();
                else if(n[0].equals("指令手册"))showCmdManual();
                else if(n[0].equals("AI助手"))showAiChat("");
                else if(n[0].equals("设置"))showSettings();
                else showHelp();});
            navBox.addView(r);
        }
        TextView sec=tv("最近保存",11,muted,true);
        sec.setPadding(dp(14),dp(10),dp(16),dp(2));navBox.addView(sec);
        ArrayList<File> files=projectFiles();
        if(files.isEmpty()){
            TextView e=tv("暂无保存的项目",12,muted,false);
            e.setPadding(dp(14),dp(6),dp(16),dp(6));navBox.addView(e);}
        for(int i=0;i<Math.min(5,files.size());i++){
            File f=files.get(i);
            LinearLayout r=row();r.setMinimumHeight(dp(46));
            r.setPadding(dp(14),0,dp(12),0);
            r.setBackground(new RippleDrawable(ColorStateList.valueOf(accentSoft),null,round(0xFFFFFFFF,8,0)));
            ToolIconView iv=new ToolIconView(this,"file",dark,accent);
            iv.setLayoutParams(new LinearLayout.LayoutParams(dp(20),dp(20)));
            r.addView(iv);
            LinearLayout tx=col();tx.setPadding(dp(10),0,0,0);
            TextView nm=tv(f.getName().replace(".json",""),13,text,false);
            nm.setSingleLine(true);nm.setEllipsize(null);
            tx.addView(nm);tx.addView(tv(relTime(f.lastModified()),11f,muted,false));
            tx.setLayoutParams(new LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,1));
            r.addView(tx);
            r.setOnClickListener(v->{closeDrawer();openProjectFile(f);});
            navBox.addView(r);
            View dv=divider();
            LinearLayout.LayoutParams dlp=new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,dp(1));
            dlp.setMargins(dp(46),0,0,0);dv.setLayoutParams(dlp);navBox.addView(dv);
        }
        ScrollView sv=scroll(navBox);
        sv.setLayoutParams(new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,0,1));
        box.addView(sv);
        box.addView(divider());
        TextView foot=tv("YuTracer v3.0.5 · 计算机网络基础",11f,muted,false);
        foot.setPadding(dp(14),dp(8),dp(16),dp(10));box.addView(foot);
        int w=Math.min((int)(getResources().getDisplayMetrics().widthPixels*0.72f),dp(280));
        FrameLayout.LayoutParams blp=new FrameLayout.LayoutParams(w,
            ViewGroup.LayoutParams.MATCH_PARENT);
        blp.gravity=Gravity.START;
        drawerPanel=box;
        drawerOverlay.addView(box,blp);
        root.addView(drawerOverlay,new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.MATCH_PARENT));
        drawerOpen=true;
        box.setTranslationX(-w);
        box.animate().translationX(0).setDuration(240)
            .setInterpolator(new android.view.animation.DecelerateInterpolator()).start();
        drawerScrim.animate().alpha(1f).setDuration(240).start();
    }

    // ---------- home ----------
    // PT Mobile blue top app bar: hamburger + title + folder + overflow
    View blueAppBar(String title,boolean back,Runnable overflow){
        LinearLayout bar=row();bar.setBackgroundColor(surface);
        bar.setMinimumHeight(dp(UiTokens.TOPBAR_DP));
        bar.setPadding(dp(4),dp(4),dp(4),dp(4));
        ToolIconView ham=new ToolIconView(this,back?"back":"menu",dark,text);
        ham.setLayoutParams(new LinearLayout.LayoutParams(dp(40),dp(40)));
        ham.setBackground(circleRipple());
        ham.setOnClickListener(v->{if(back)onBackPressed();else showDrawer();});
        bar.addView(ham);
        TextView t=tv(title,UiTokens.TITLE_SP,text,true);
        t.setSingleLine(true);t.setEllipsize(null);
        fitLabelFloor(t,Math.max(90,screenDpW()-(40+(back?0:40)+(overflow!=null?40:0)+16)),11f);
        t.setSingleLine(true);t.setMaxLines(1);
        t.setPadding(dp(4),0,dp(4),0);t.setMinimumHeight(dp(40));
        t.setGravity(Gravity.CENTER_VERTICAL);
        if(title.length()>12)t.setOnClickListener(v->
            infoDialog("标题",title));
        t.setLayoutParams(new LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,1));
        bar.addView(t);
        if(!back){
            ToolIconView save=new ToolIconView(this,"save",dark,accent);
            save.setLayoutParams(new LinearLayout.LayoutParams(dp(40),dp(40)));
            save.setBackground(circleRipple());
            save.setOnClickListener(v->saveProjectToFile());
            bar.addView(save);
        }
        if(overflow!=null){
            ToolIconView dots=new ToolIconView(this,"overflow",dark,muted);
            dots.setLayoutParams(new LinearLayout.LayoutParams(dp(40),dp(40)));
            dots.setBackground(circleRipple());
            dots.setOnClickListener(v->overflow.run());
            bar.addView(dots);
        }
        return bar;
    }
    String relTime(long ms){
        long diff=System.currentTimeMillis()-ms;
        if(diff<3600_000)return "修改于 "+Math.max(1,diff/60000)+" 分钟前";
        if(diff<86400_000)return "修改于 "+(diff/3600000)+" 小时前";
        return "修改于 "+(diff/86400000)+" 天前";
    }
    ArrayList<File> projectFiles(){
        File[] files=projectsDir().listFiles();
        ArrayList<File> list=new ArrayList<File>();
        if(files!=null)for(File f:files)if(f.getName().endsWith(".json"))list.add(f);
        Collections.sort(list,(a,b)->Long.compare(b.lastModified(),a.lastModified()));
        return list;
    }
    // Mobile home: blue bar + section chips (horizontal scroll) +
    // full-width recent list (vertical scroll) + bottom actions
    void showHome(){
        page="home";applyTheme();
        LinearLayout root=col();root.setBackgroundColor(bg);
        root.addView(blueAppBar("最近项目",true,()->menuDialog("项目",
            new String[]{"新建项目","打开项目","课程实验","设置","帮助"},
            new Runnable[]{()->newProjectDialog(),()->showProjects(),()->showLabs(),
                ()->showSettings(),()->showHelp()})));
        LinearLayout chips=row();chips.setPadding(dp(8),dp(6),dp(8),dp(2));
        String[][] secs={{"最近项目","clock"},{"我的项目","open"},
            {"课程实验","book"},{"帮助","help"}};
        for(String[] sec:secs){
            boolean sel=homeSection.equals(sec[0]);
            LinearLayout item=row();item.setPadding(dp(10),0,dp(10),0);
            item.setMinimumHeight(dp(UiTokens.SEG_DP));
            item.setBackground(sel?round(accentFill,UiTokens.RADIUS,0)
                :null);
            ToolIconView iv=new ToolIconView(this,sec[1],dark,sel?0xFFFFFFFF:text);
            iv.setLayoutParams(new LinearLayout.LayoutParams(dp(20),dp(20)));
            item.addView(iv);
            TextView lb=tv(sec[0],12.5f,sel?0xFFFFFFFF:text,sel);lb.setSingleLine(true);
            lb.setPadding(dp(6),0,0,0);item.addView(lb);
            LinearLayout.LayoutParams ilp=new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,ViewGroup.LayoutParams.WRAP_CONTENT);
            ilp.setMargins(dp(4),0,dp(4),0);item.setLayoutParams(ilp);
            item.setOnClickListener(v->{
                if(sec[0].equals("课程实验"))showLabs();
                else if(sec[0].equals("帮助"))showHelp();
                else{homeSection=sec[0];showHome();}});
            chips.addView(item);
        }
        root.addView(hScroll(chips));
        LinearLayout body=col();body.setPadding(dp(14),dp(6),dp(14),dp(12));
        body.addView(tv(homeSection,15,text,true));
        LinearLayout cur=row();cur.setPadding(dp(8),dp(6),dp(8),dp(6));cur.setMinimumHeight(dp(48));
        cur.setBackground(new RippleDrawable(ColorStateList.valueOf(accentSoft),null,round(0xFFFFFFFF,8,0)));
        ToolIconView curIcon=new ToolIconView(this,"file",dark,accent);
        curIcon.setLayoutParams(new LinearLayout.LayoutParams(dp(36),dp(36)));
        cur.addView(curIcon);
        LinearLayout curText=col();curText.setPadding(dp(10),0,dp(6),0);
        TextView curName=tv(project.name,14,text,true);curName.setSingleLine(true);
        curName.setEllipsize(null);
        curText.addView(curName);
        curText.addView(tv("当前项目 · "+project.devices.size()+" 台设备 · "
            +project.links.size()+" 条连线",12,muted,false));
        curText.setLayoutParams(new LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,1));
        cur.addView(curText);
        TextView go=tv("继续",13,accent,true);cur.addView(go);
        LinearLayout.LayoutParams curLp=new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.WRAP_CONTENT);
        curLp.setMargins(0,dp(6),0,dp(4));cur.setLayoutParams(curLp);
        cur.setOnClickListener(v->showCanvas());
        body.addView(cur);
        ArrayList<File> list=projectFiles();
        if(list.isEmpty()){
            TextView empty=tv("暂无保存的项目，点下方「新建项目」开始，或继续当前拓扑。",13,muted,false);
            empty.setGravity(Gravity.CENTER);empty.setPadding(dp(14),dp(28),dp(16),dp(28));
            body.addView(empty);
        }
        for(File f:list){
            LinearLayout r=row();r.setPadding(dp(6),dp(10),dp(2),dp(10));
            r.setMinimumHeight(dp(52));
            ToolIconView fi=new ToolIconView(this,"file",dark,accent);
            fi.setLayoutParams(new LinearLayout.LayoutParams(dp(32),dp(32)));
            r.addView(fi);
            LinearLayout tx=col();tx.setPadding(dp(10),0,dp(6),0);
            TextView nm=tv(f.getName().replace(".json",""),14.5f,text,false);
            nm.setSingleLine(true);nm.setEllipsize(null);
            tx.addView(nm);
            tx.addView(tv(relTime(f.lastModified()),11.5f,muted,false));
            tx.setLayoutParams(new LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,1));
            r.addView(tx);
            ToolIconView dots=new ToolIconView(this,"overflow",dark,muted);
            dots.setLayoutParams(new LinearLayout.LayoutParams(dp(40),dp(40)));
            dots.setOnClickListener(v->menuDialog(f.getName().replace(".json",""),
                new String[]{"打开","删除"},
                new Runnable[]{()->openProjectFile(f),
                    ()->confirmDialog("删除项目","确定删除 "+f.getName()+"？",()->{f.delete();showHome();})}));
            r.addView(dots);
            r.setOnClickListener(v->openProjectFile(f));
            body.addView(r);body.addView(divider());
        }
        root.addView(scroll(body),new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,0,1));
        LinearLayout btns=row();btns.setBackgroundColor(surface);
        btns.setPadding(dp(10),dp(8),dp(10),dp(10));
        Button newB=btn("+ 新建项目",true);
        newB.setOnClickListener(v->newProjectDialog());
        Button openB=btn("打开项目",false);
        openB.setOnClickListener(v->showProjects());
        addWeighted(btns,newB);addWeighted(btns,openB);
        root.addView(btns);
        setRoot(root);
    }
    void projectSwitchCleanup(){
        AiTools.resetProjectState();
        dialogDev=null;pcDev=null;devTab="命令行";configSel="全局设置";}
    void newProjectDialog(){
        inputDialog("新建项目","项目名称","未命名项目",name->{
            project=new Project();project.name=name.length()>0?name:"未命名项目";
            curLabTitle="";projectSwitchCleanup();resetCanvasState();autosave();showCanvas();});
    }
    void openProjectFile(File f){
        try{project=Json.projectFromJson(readFile(f));curLabTitle="";
            projectSwitchCleanup();resetCanvasState();autosave();showCanvas();}
        catch(Exception e){notify("打开失败："+e.getMessage());}
    }
    void showHelp(){
        infoDialog("帮助 · 手势与操作",
            "打开 App 直接进画布，左上角菜单开抽屉。\n\n"
            +"【手势】\n"
            +"单击设备选中 · 双击打开 · 长按快捷菜单\n"
            +"拖设备移动 · 拖空白平移 · 双指缩放\n"
            +"单击空白取消选中/放置\n"
            +"返回键先关弹窗/面板\n\n"
            +"【添加与连线】\n"
            +"底部选分类→点型号选中→点画布放置\n"
            +"连接线选好后依次点两台设备，再选端口\n"
            +"注释/绘图在「更多」里选工具\n\n"
            +"【模拟】\n"
            +"PDU/复杂PDU 依次点源、目标设备\n"
            +"底部切实时/模拟，模拟可逐跳看事件\n"
            +"画布左上切逻辑/物理视图\n\n"
            +"【课程】抽屉「课程实验」打开拓扑，"
            +"做完点检查结果自动验证。");
    }

    // ---------- canvas ----------
    void showCanvas(){draftScope="page:"+page;
        if(toolNavGuard)return;
        page="canvas";applyTheme();
        if(canvas!=null&&!viewReset){savedScale=canvas.scale;savedOffX=canvas.offX;savedOffY=canvas.offY;}
        viewReset=false;
        animHandler.removeCallbacksAndMessages(null);simAuto=false;
        LinearLayout root=col();root.setBackgroundColor(bg);
        // Mobile chrome: exactly 2 top rows (blue app bar + tool row).
        root.addView(blueAppBar(project.name,false,()->canvasMenu()));
        root.addView(buildToolRow());
        canvas=new CanvasView(this);
        canvas.project=project;canvas.engine=new Engine(project);canvas.linkMode=linkMode;canvas.linkFirst=linkFirst;
        canvas.toolMode=toolMode;canvas.pduFirst=toolMode.equals("cpdu")?cpduFirst:pduFirst;
        canvas.placing=placement.hasPending();
        canvas.showGrid=project.showGrid;
        canvas.showPortLabels=optPortLabels;canvas.showNameLabels=optNameLabels;
        canvas.showModelLabels=optModelLabels;
        canvas.density=getResources().getDisplayMetrics().density;
        canvas.compact=compact;
        if(savedScale>0){canvas.scale=savedScale;canvas.offX=savedOffX;canvas.offY=savedOffY;canvas.fitted=true;}
        canvas.bg=bg;canvas.workspace=workspace;canvas.grid=grid;canvas.text=text;canvas.muted=muted;
        canvas.border=border;canvas.accent=accent;canvas.accentSoft=accentSoft;canvas.dark=dark;
        canvas.listener=new CanvasView.Listener(){
            public void onSelect(){refreshSelPanel();}
            public void onChanged(){autosave();}
            public void onLinkTap(Device d){linkTap(d);}
            public void onOpen(Device d){openDevice(d);}
            public void onToolTap(Device d,Link l,Note n,float wx,float wy){toolTap(d,l,n,wx,wy);}
            public void onCoord(float wx,float wy){
                if(coordView!=null)coordView.setText("x: "+(int)wx+", y: "+(int)wy);}
            public void onShape(String kind,float x,float y,float x2,float y2){
                Shape sh=new Shape(project.nextId++,kind,x,y,x2,y2);
                project.shapes.add(sh);touch();
                if(canvas!=null){canvas.selShape=sh.id;canvas.invalidate();}
                refreshSelPanel();}
            public void onPlaceTap(float wx,float wy){placePendingAt(wx,wy);}
            public void onLongPress(Device d){deviceContextMenu(d);}
            public void onOpenNote(Note n){editNote(n);}
            public void onLongPressNote(Note n){
                confirmDialog("删除注释","确定删除这条注释？",()->{
                    snapshotUndo("注释");project.notes.remove(n);touch();showCanvasKeepSel();});}
        };
        // Canvas dominates; 逻辑/物理 segmented + coords overlay on canvas
        FrameLayout mid=new FrameLayout(this);
        mid.addView(canvas,new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.MATCH_PARENT));
        LinearLayout seg=row();
        seg.setBackground(round(dark?0xE61A2027:0xE6FFFFFF,UiTokens.RADIUS,border));
        seg.setPadding(dp(2),dp(2),dp(2),dp(2));
        TextView logical=segTab("逻辑",true);
        logical.setClickable(false);
        TextView physical=segTab("物理",false);
        physical.setOnClickListener(v->showPhysical());
        seg.addView(logical);seg.addView(physical);
        FrameLayout.LayoutParams segLp=new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,ViewGroup.LayoutParams.WRAP_CONTENT);
        segLp.gravity=Gravity.START|Gravity.TOP;segLp.setMargins(dp(8),dp(8),0,0);
        mid.addView(seg,segLp);
        coordView=tv("x: 0, y: 0",11,muted,false);coordView.setSingleLine(true);
        coordView.setBackground(round(dark?0xCC1A2027:0xCCFFFFFF,8,border));
        coordView.setPadding(dp(6),dp(2),dp(6),dp(2));
        FrameLayout.LayoutParams coordLp=new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,ViewGroup.LayoutParams.WRAP_CONTENT);
        coordLp.gravity=Gravity.START|Gravity.BOTTOM;coordLp.setMargins(dp(8),0,0,dp(8));
        mid.addView(coordView,coordLp);
        LinearLayout zoomCol=col();
        zoomCol.setBackground(round(dark?0xE61C2632:0xE6FFFFFF,UiTokens.RADIUS,border));
        zoomCol.setPadding(0,0,0,0);
        String[][] zb={{"plus","放大"},{"minus","缩小"},{"fit","复位"}};
        for(int zi=0;zi<zb.length;zi++){
            String[] z=zb[zi];
            ToolIconView b=new ToolIconView(this,z[0],dark,text);
            b.setBackground(new RippleDrawable(ColorStateList.valueOf(accentSoft),
                null,round(0xFFFFFFFF,UiTokens.RADIUS,0)));
            LinearLayout.LayoutParams zlp=new LinearLayout.LayoutParams(dp(40),dp(40));
            b.setLayoutParams(zlp);
            final String act=z[1];
            b.setOnClickListener(v->{if(act.equals("放大"))zoomBy(1.25f);
                else if(act.equals("缩小"))zoomBy(0.8f);else fitCanvas();});
            zoomCol.addView(b);
            if(zi<zb.length-1){View zd=divider();
                LinearLayout.LayoutParams zdlp=new LinearLayout.LayoutParams(dp(20),dp(1));
                zdlp.gravity=Gravity.CENTER_HORIZONTAL;zd.setLayoutParams(zdlp);
                zoomCol.addView(zd);}
        }
        FrameLayout.LayoutParams zclp=new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,ViewGroup.LayoutParams.WRAP_CONTENT);
        zclp.gravity=Gravity.END|Gravity.CENTER_VERTICAL;zclp.setMargins(0,0,dp(6),0);
        mid.addView(zoomCol,zclp);
        undoPill=null;
        if(undoJson!=null&&optUndoDelete&&System.currentTimeMillis()<undoUntil){
            LinearLayout pill=row();
            pill.setBackground(round(dark?0xF01E2833:0xF01F2733,UiTokens.RADIUS,0));
            pill.setPadding(dp(14),dp(6),dp(6),dp(6));
            TextView ut=tv("已删除 "+undoLabel,12,0xFFFFFFFF,false);
            ut.setSingleLine(true);ut.setEllipsize(null);
            ut.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,ViewGroup.LayoutParams.WRAP_CONTENT));
            pill.addView(ut);
            TextView ub=tv("撤销",12.5f,0xFF8FC3F5,true);ub.setGravity(Gravity.CENTER);
            ub.setMinimumWidth(dp(52));ub.setMinimumHeight(dp(40));
            ub.setOnClickListener(v->undoDelete());pill.addView(ub);
            FrameLayout.LayoutParams pillLp=new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,ViewGroup.LayoutParams.WRAP_CONTENT);
            pillLp.gravity=Gravity.CENTER_HORIZONTAL|Gravity.BOTTOM;
            pillLp.setMargins(dp(16),0,dp(16),dp(12));
            mid.addView(pill,pillLp);undoPill=pill;
            animHandler.postDelayed(()->{if(undoPill!=null)undoPill.setVisibility(View.GONE);},
                Math.max(600,undoUntil-System.currentTimeMillis()));
        }
        root.addView(mid,new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,0,1));
        hintPanel=col();hintPanel.setBackgroundColor(accentSoft);root.addView(hintPanel);
        simPanel=col();simPanel.setBackgroundColor(surface);root.addView(simPanel);
        pduPanel=col();pduPanel.setBackgroundColor(surface);root.addView(pduPanel);
        selPanel=col();selPanel.setBackgroundColor(surface);root.addView(selPanel);
        trayView=buildTray();root.addView(trayView);
        root.addView(buildStatusRow(),new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,dp(48)));
        setRoot(root);refreshHint();refreshSelPanel();refreshSimPanel();refreshPduPanel();
    }
    TextView segTab(String label,boolean sel){
        TextView t=tv(label,12,sel?0xFFFFFFFF:muted,sel);
        t.setGravity(Gravity.CENTER);t.setSingleLine(true);
        t.setPadding(dp(12),0,dp(12),0);
        t.setLayoutParams(new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,dp(UiTokens.SEG_DP)));
        t.setBackground(sel?round(accentFill,UiTokens.RADIUS,0):null);
        return t;
    }
    // One compact tool row (mobile): main tools + 更多 overflow
    View buildToolRow(){
        // v1.7: 12dp side padding, 7 equal cells, selected bg inset 4dp
        // inside its cell (never touches screen edge), fixed height.
        LinearLayout bar=row();bar.setBackgroundColor(surface);
        int rowH=(screenDpW()<350||getResources().getConfiguration().fontScale>1.15f)?60:46; // narrow/large-font: labels may wrap 2 lines
        bar.setPadding(dp(8),0,dp(8),0);
        bar.setMinimumHeight(dp(rowH));
        String[][] tools={{"select","选择"},{"inspect","检查"},{"delete","删除"},
            {"note","注释"},{"pdu","PDU"},{"cpdu","复杂PDU"},{"more","更多"}};
        for(String[] t:tools){
            boolean sel=!t[0].equals("more")&&toolMode.equals(t[0])&&!placement.hasPending();
            FrameLayout cell=new FrameLayout(this);
            LinearLayout b=col();b.setGravity(Gravity.CENTER);
            b.setBackground(sel?round(accentSoft,10,0)
                :new RippleDrawable(ColorStateList.valueOf(accentSoft),null,round(0xFFFFFFFF,10,0)));
            FrameLayout.LayoutParams blp=new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,dp((screenDpW()<350||getResources().getConfiguration().fontScale>1.15f)?54:40));
            blp.setMargins(dp(2),dp(3),dp(2),dp(3));blp.gravity=Gravity.CENTER;
            b.setLayoutParams(blp);
            int isz=(screenDpW()<350||getResources().getConfiguration().fontScale>1.15f)?13:16;
            ToolIconView iv=new ToolIconView(this,t[0].equals("more")?"menu":t[0],dark,sel?accent:text);
            LinearLayout.LayoutParams ivlp=new LinearLayout.LayoutParams(dp(isz),dp(isz));
            ivlp.gravity=Gravity.CENTER_HORIZONTAL;iv.setLayoutParams(ivlp);
            b.addView(iv);
            TextView lb=tv(t[1],11,sel?accent:muted,sel);
            lb.setGravity(Gravity.CENTER);
            // equal cells: label >=11sp, auto-fit then wrap, no truncation
            float cellDp=(screenDpW()-16)/7f-6;
            fitLabel(lb,cellDp);
            lb.setPadding(0,dp(1),0,0);b.addView(lb);
            cell.addView(b);
            cell.setLayoutParams(new LinearLayout.LayoutParams(0,dp(rowH),1));
            cell.setOnClickListener(v->{
                if(t[0].equals("more")){moreToolsMenu();return;}
                placement.cancel();
                if(toolMode.equals(t[0])&&!t[0].equals("select"))setTool("select");
                else setTool(t[0]);
            });
            bar.addView(cell);
        }
        LinearLayout wrap=col();wrap.addView(bar);wrap.addView(divider());return wrap;
    }
    void moreToolsMenu(){
        LinearLayout list=col();
        list.addView(sheetSec("工具"));
        list.addView(sheetPair(
            sheetRow("move","移动工具",true,false,()->setTool("move")),
            sheetRow("line","直线标注",true,false,()->setTool("line"))));
        list.addView(sheetPair(
            sheetRow("rect","矩形标注",true,false,()->setTool("rect")),
            sheetRow("ellipse","椭圆标注",true,false,()->setTool("ellipse"))));
        list.addView(sheetPair(
            sheetRow("undo","撤销删除",undoJson!=null,false,()->undoDelete()),
            sheetRow("grid","全部设备",true,false,()->showDevicePicker())));
        list.addView(sheetPair(
            sheetRow("calc","子网计算器",true,false,()->subnetCalc()),
            sheetRow("spark","AI助手",true,false,()->showAiChat(""))));
        list.addView(sheetSec("视图"));
        list.addView(sheetPair(
            sheetRow("zoomin","放大画布",true,false,()->zoomBy(1.25f)),
            sheetRow("zoomout","缩小画布",true,false,()->zoomBy(0.8f))));
        list.addView(sheetPair(
            sheetRow("fit","复位视图",true,false,()->fitCanvas()),
            sheetRow("eye","物理视图",true,false,()->showPhysical())));
        list.addView(sheetSec("面板"));
        list.addView(sheetPair(
            sheetRow("book","实验指导",true,false,
                ()->{if(curLabTitle.length()>0)showActivity();else showLabs();}),
            sheetRow("list","PDU 列表",true,false,()->{
                showPduList=!showPduList;refreshPduPanel();showCanvasKeepSel();})));
        list.addView(sheetPair(
            sheetRow("list","事件列表开关",true,false,()->{
                showEventList=!showEventList;refreshSimPanel();}),
            sheetRow("clock",timerSpeed>1?"计时恢复正常":"计时快进 ×10",true,false,()->{
                timerSpeed=timerSpeed>1?1:10;
                notify(timerSpeed>1?"计时快进 ×10":"计时正常速度");})));
        showCategorizedSheet("更多工具","标注 · 视图 · 面板",list);
    }
    // Placement hint bar: shows pending selection, continuous toggle, cancel

    // v2.0: one contextual surface at a time. While the simulation or
    // PDU panel is open the tray auto-collapses and hint/selection rows
    // hide, so panels never stack and eat the canvas.
    boolean panelOpen(){return !simSteps.isEmpty()||showPduList;}
    void applyContextSurfaces(){
        boolean open=panelOpen();
        if(trayView!=null)trayView.setVisibility(open?View.GONE:View.VISIBLE);
        if(hintPanel!=null)hintPanel.setVisibility(open?View.GONE:View.VISIBLE);
        if(selPanel!=null)selPanel.setVisibility(open?View.GONE:View.VISIBLE);
    }
    void refreshHint(){
        if(hintPanel==null)return;
        hintPanel.removeAllViews();
        String msg=null;
        if(placement.hasPending())msg=placement.hint();
        else if(linkMode){
            if(optAutoPort)msg=linkFirst>=0?"已选第一台设备，再点目标设备完成连线"
                :"连线模式（"+cableLabel(cableChoice)+"）：依次点两台设备";
            else if(portPicker.state==PortPicker.FIRST_PORT)msg="选第一台设备的端口";
            else if(portPicker.state==PortPicker.SECOND_DEV){
                Device fd=project.dev(portPicker.firstDev);
                msg="已选 "+(fd!=null?fd.name:"")+" "+PortPicker.shortName(portPicker.firstPort)
                    +"，再点第二台设备";}
            else if(portPicker.state==PortPicker.SECOND_PORT)msg="选第二台设备的端口";
            else msg="连线模式（"+cableLabel(cableChoice)+"）：点第一台设备选端口";
        }
        else if(toolMode.equals("pdu"))msg=pduFirst>=0?"简单 PDU：再点目标设备":"简单 PDU：先点源设备";
        else if(toolMode.equals("cpdu"))msg=cpduFirst>=0?"复杂 PDU：再点目标设备":"复杂 PDU：先点源设备";
        else if(toolMode.equals("note"))msg="注释工具：点画布空白处放置";
        else if(toolMode.equals("line")||toolMode.equals("rect")||toolMode.equals("ellipse"))
            msg="绘图工具：在画布上拖动绘制";
        else if(toolMode.equals("inspect"))msg="检查工具：点一台设备看接口/路由/ARP";
        else if(toolMode.equals("delete"))msg="删除工具：点设备、连线、注释或图形";
        if(msg==null&&statusMsg.length()>0
            &&System.currentTimeMillis()<statusUntil)msg=statusMsg;
        if(msg==null){hintPanel.setPadding(0,0,0,0);return;}
        hintPanel.setPadding(dp(12),dp(2),dp(8),dp(2));hintPanel.setMinimumHeight(dp(40));
        LinearLayout r=row();
        TextView t=tv(msg,12,text,true);wrapLabel(t,2);
        t.setLayoutParams(new LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,1));
        r.addView(t);
        if(placement.hasPending()){
            Button cont=toolBtn(placement.continuous?"连续放置：开":"连续放置：关",
                placement.continuous);
            cont.setOnClickListener(v->{placement.continuous=!placement.continuous;refreshHint();});
            r.addView(cont);
        }
        Button cancel=toolBtn("取消",false);
        cancel.setOnClickListener(v->{
            placement.cancel();linkMode=false;linkFirst=-1;portPicker.cancel();dismissPortPopup();
            toolMode="select";pduFirst=-1;cpduFirst=-1;showCanvasKeepSel();});
        r.addView(cancel);
        hintPanel.addView(r);
        applyContextSurfaces();
    }
    String cableLabel(String kind){
        if(kind.equals("auto"))return "自动";
        if(kind.equals("console"))return "控制线";
        return CanvasView.cableName(kind);
    }
    // Select a model (tray/picker tap): highlight only, do NOT place yet
    void selectPending(DevType t,String model){
        if(placement.isSelected(t,model)){placement.cancel();}
        else{placement.select(t,model);linkMode=false;linkFirst=-1;toolMode="select";}
        showCanvasKeepSel();
    }
    void placePendingAt(float wx,float wy){
        if(!placement.hasPending())return;
        DevType t=placement.type;String model=placement.model;
        Device d=project.add(t,wx,wy);
        if(model.length()>0&&Device.validModel(t,model))d.applyModel(model);
        boolean stay=placement.afterPlace();
        touch();
        if(stay){showCanvasKeepSel();
            if(canvas!=null){canvas.selDev=d.id;canvas.invalidate();}
            refreshSelPanel();refreshHint();
            }
        else{showCanvas();
            if(canvas!=null){canvas.selDev=d.id;canvas.invalidate();}
            refreshSelPanel();
            }
    }
    // Overflow menu groups （文件/编辑/选项/视图/工具/窗口/帮助）, all real
    void openMenu(String m){
        if(m.equals("文件"))menuDialog("文件",
            new String[]{"新建项目","打开项目…","保存项目","另存为…","导出项目文件（JSON）","导入项目文件","分享项目","退出 YuTracer"},
            new Runnable[]{()->newProjectDialog(),
                ()->showProjects(),()->saveProjectToFile(),()->saveProject(),()->exportProject(),
                ()->importProject(),()->shareProject(),()->confirmExit()});
        else if(m.equals("编辑"))menuDialog("编辑",
            new String[]{"复制选中设备","删除选中","撤销删除","添加注释","清空画布"},
            new Runnable[]{()->copySelected(),()->deleteSelected(),()->undoDelete(),
                ()->{setTool("note");},
                ()->confirmDialog("清空画布","删除全部设备、连线和注释？",()->{
                    project.devices.clear();project.links.clear();project.notes.clear();
                    project.shapes.clear();project.pdus.clear();
                    resetCanvasState();touch();showCanvas();})});
        else if(m.equals("选项"))menuDialog("选项",
            new String[]{"设置（标签/撤销/模拟速度）","主题：浅色","主题：深色（整体）","主题：跟随系统"},
            new Runnable[]{()->showSettings(),()->setTheme("light"),()->setTheme("dark"),
                ()->setTheme("system")});
        else if(m.equals("视图"))menuDialog("视图",
            new String[]{"复位视图","放大","缩小",project.showGrid?"隐藏网格":"显示网格","物理视图","逻辑视图"},
            new Runnable[]{()->fitCanvas(),()->zoomBy(1.25f),()->zoomBy(0.8f),
                ()->{project.showGrid=!project.showGrid;autosave();
                    if(canvas!=null){canvas.showGrid=project.showGrid;canvas.invalidate();}},
                ()->showPhysical(),()->showCanvas()});
        else if(m.equals("工具"))menuDialog("工具",
            new String[]{"AI助手","课程实验","子网计算器","检查选中设备","简单 PDU","复杂 PDU","全部设备（设备库）"},
            new Runnable[]{()->showAiChat(""),()->showLabs(),()->subnetCalc(),()->inspectSelected(),
                ()->setTool("pdu"),()->setTool("cpdu"),
                ()->showDevicePicker()});
        else if(m.equals("窗口"))menuDialog("窗口",
            new String[]{"逻辑视图","物理视图",
                (showPduList?"隐藏":"显示")+" PDU 列表",
                (showEventList?"隐藏":"显示")+" 事件列表",
                curLabTitle.length()>0?"实验指导":"课程实验"},
            new Runnable[]{()->showCanvas(),()->showPhysical(),
                ()->{showPduList=!showPduList;refreshPduPanel();showCanvasKeepSel();},
                ()->{showEventList=!showEventList;refreshSimPanel();},
                ()->{if(curLabTitle.length()>0)showActivity();else showLabs();}});
        else menuDialog("帮助",
            new String[]{"使用说明","关于 YuTracer"},
            new Runnable[]{()->showHelp(),
                ()->infoDialog("关于 YuTracer",
                    "YuTracer v3.0.5\n为《计算机网络基础》制作的手机版网络模拟器。\n\n"
                    +"教学模拟，非思科官方产品；不兼容 .pkt，"
                    +"无线与防火墙高级模拟不在本版范围。")});
    }
    void confirmExit(){
        LinearLayout box=sheetBox("退出 YuTracer");
        box.addView(sheetMsg("未保存的更改将丢失。要保存你的工作吗？"));
        Button yes=sheetPrimary("保存并退出");
        Button no=sheetSecondary("不保存");
        Button cancel=sheetSecondary("取消");
        box.addView(sheetBtnRow(cancel,no,yes));
        AlertDialog dlg=showSheet(box);
        yes.setOnClickListener(v->{dlg.dismiss();saveProjectToFile();finish();});
        no.setOnClickListener(v->{dlg.dismiss();finish();});
        cancel.setOnClickListener(v->dlg.dismiss());
    }
    void saveProjectToFile(){
        try{String fn=project.name.replaceAll("[\\\\/:*?\"<>|]","_")+".json";
            writeFile(new File(projectsDir(),fn),Json.projectToJson(project));
            autosave();notify("已保存到我的项目");}
        catch(Exception e){notify("保存失败："+e.getMessage());}}
    void setTheme(String mode){themeMode=mode;
        getSharedPreferences("yutracer",MODE_PRIVATE).edit().putString("theme",mode).apply();
        showCanvas();}
    void resetCanvasState(){linkMode=false;linkFirst=-1;portPicker.cancel();dismissPortPopup();toolMode="select";pduFirst=-1;cpduFirst=-1;
        placement.cancel();
        simSteps.clear();simPath.clear();simEvents.clear();undoJson=null;savedScale=0;viewReset=true;}
    void fitCanvas(){if(canvas!=null){canvas.fitView();
        savedScale=canvas.scale;savedOffX=canvas.offX;savedOffY=canvas.offY;}}
    void zoomBy(float f){if(canvas==null)return;
        float ns=Math.max(0.35f,Math.min(2.8f,canvas.scale*f));
        float fx=canvas.getWidth()/2f,fy=canvas.getHeight()/2f;
        canvas.offX=fx-(fx-canvas.offX)*(ns/canvas.scale);
        canvas.offY=fy-(fy-canvas.offY)*(ns/canvas.scale);
        canvas.scale=ns;canvas.invalidate();
        savedScale=canvas.scale;savedOffX=canvas.offX;savedOffY=canvas.offY;}
    Device selectedDevice(){return canvas!=null&&canvas.selDev>=0?project.dev(canvas.selDev):null;}
    void copySelected(){Device d=selectedDevice();
        if(d==null){notify("先在画布上选中一台设备");return;}
        String nm=d.name+"_copy";int i=2;
        while(project.devByName(nm)!=null)nm=d.name+"_copy"+(i++);
        Device nd=d.copy(project.nextId++,nm);project.devices.add(nd);
        touch();showCanvas();canvas.selDev=nd.id;refreshSelPanel();notify("已复制为 "+nm);}
    void deleteSelected(){
        if(canvas==null)return;
        Device d=selectedDevice();
        if(d!=null){confirmDialog("删除设备","确定删除 "+d.name+" 及其连线？",()->{
            snapshotUndo(d.name);project.removeDevice(d.id);touch();showCanvas();});return;}
        if(canvas.selLink>=0){Link sel=null;
            for(Link l:project.links)if(l.id==canvas.selLink)sel=l;
            if(sel!=null){final Link fl=sel;
                confirmDialog("删除连线","确定删除这条连线？",()->{
                    snapshotUndo("连线");project.links.remove(fl);touch();showCanvas();});return;}}
        if(canvas.selNote>=0){Note n=project.note(canvas.selNote);
            if(n!=null){confirmDialog("删除注释","确定删除这条注释？",()->{
                snapshotUndo("注释");project.notes.remove(n);touch();showCanvas();});return;}}
        if(canvas.selShape>=0){Shape sh=project.shape(canvas.selShape);
            if(sh!=null){confirmDialog("删除图形","确定删除这个图形标注？",()->{
                snapshotUndo("图形");project.shapes.remove(sh);touch();showCanvas();});return;}}
        notify("先选中设备、连线、注释或图形");}
    void inspectSelected(){Device d=selectedDevice();
        if(d==null){setTool("inspect");notify("检查工具：点一台设备查看接口/路由/ARP");return;}
        infoDialog("检查 · "+d.name+"（"+typeName(d.type)+"）",new Engine(project).inspectText(d));}
    void subnetCalc(){
        inputDialog("子网计算器","IP/前缀，如 192.168.1.10/24","192.168.1.10/24",in->{
            String[] parts=in.split("/");
            if(parts.length!=2||!Ip.valid(parts[0].trim())){
                notify("格式错误，示例 192.168.1.10/24");return;}
            int prefix;try{prefix=Integer.parseInt(parts[1].trim());}
            catch(Exception e){notify("前缀长度应为 0-32");return;}
            if(prefix<0||prefix>32){notify("前缀长度应为 0-32");return;}
            String ip=parts[0].trim(),mask=Ip.maskFromPrefix(prefix);
            long net=Ip.parse(Ip.network(ip,mask));
            long hostBits=(~Ip.parse(mask))&0xFFFFFFFFL;
            long bcast=net|hostBits;
            long hosts=prefix>=31?0:(1L<<(32-prefix))-2;
            infoDialog("子网计算结果",
                "IP 地址："+ip+"/"+prefix+"\n"
                +"子网掩码："+mask+"\n"
                +"网络地址："+Ip.fmt(net)+"\n"
                +"广播地址："+Ip.fmt(bcast)+"\n"
                +"可用主机："+(hosts>0?Ip.fmt(net+1)+" - "+Ip.fmt(bcast-1):"无（/31 或 /32）")+"\n"
                +"主机数量："+hosts);
        });
    }
    View vDivider(){View v=new View(this);v.setBackgroundColor(border);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(1),dp(34));
        lp.setMargins(dp(3),0,dp(3),0);v.setLayoutParams(lp);return v;}
    View toolBarBtn(String icon,String label,Runnable act){
        LinearLayout b=col();b.setGravity(Gravity.CENTER_HORIZONTAL);
        b.setPadding(dp(4),dp(1),dp(4),dp(1));
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(accentSoft),null,round(0xFFFFFFFF,8,0)));
        ToolIconView iv=new ToolIconView(this,icon,dark,text);
        iv.setLayoutParams(new LinearLayout.LayoutParams(dp(22),dp(22)));
        b.addView(iv);
        TextView lb=tv(label,11,muted,false);wrapLabel(lb,2);
        lb.setGravity(Gravity.CENTER);b.addView(lb);
        b.setMinimumHeight(dp(40));b.setMinimumWidth(dp(40));
        b.setOnClickListener(v->act.run());
        return b;
    }
    static String fmtTime(long sec){
        return String.format("%02d:%02d:%02d",sec/3600,(sec/60)%60,sec%60);}
    void startTimer(){
        timerHandler.removeCallbacksAndMessages(null);
        timerHandler.postDelayed(new Runnable(){public void run(){
            elapsedSec+=timerSpeed;
            if(timerView!=null)timerView.setText("时间 "+fmtTime(elapsedSec));
            timerHandler.postDelayed(this,1000);
        }},1000);
    }
    // undo-delete snapshot (Options: Enable Undo Delete)
    void snapshotUndo(String label){
        if(!optUndoDelete)return;
        undoJson=Json.projectToJson(project);undoLabel=label;
        undoUntil=System.currentTimeMillis()+5000;
    }
    void undoDelete(){
        if(undoJson==null){notify("没有可撤销的删除");return;}
        try{project=Json.projectFromJson(undoJson);undoJson=null;
            autosave();showCanvas();notify("已撤销删除");}
        catch(Exception e){notify("撤销失败："+e.getMessage());}
    }
    void setTool(String mode){
        placement.cancel();
        toolMode=mode;
        if(!mode.equals("pdu"))pduFirst=-1;
        if(!mode.equals("cpdu"))cpduFirst=-1;
        if(linkMode&&!mode.equals("select")){linkMode=false;linkFirst=-1;}
        showCanvasKeepSel();
    }
    // common-tools tap dispatch from canvas
    void toolTap(Device d,Link l,Note n,float wx,float wy){
        if(toolMode.equals("inspect")){
            if(d!=null)infoDialog("检查 · "+d.name+"（"+typeName(d.type)+"）",
                new Engine(project).inspectText(d));
            else notify("检查工具：请点一台设备");
        }else if(toolMode.equals("delete")){
            if(d!=null)confirmDialog("删除设备","确定删除 "+d.name+" 及其连线？",()->{
                snapshotUndo(d.name);project.removeDevice(d.id);touch();showCanvasKeepSel();});
            else if(l!=null)confirmDialog("删除连线","确定删除这条连线？",()->{
                snapshotUndo("连线");project.links.remove(l);touch();showCanvasKeepSel();});
            else if(n!=null)confirmDialog("删除注释","确定删除这条注释？",()->{
                snapshotUndo("注释");project.notes.remove(n);touch();showCanvasKeepSel();});
            else{Shape sh=canvas!=null?canvas.hitShape(
                    canvas.sx(wx),canvas.sy(wy)):null;
                if(sh!=null)confirmDialog("删除图形","确定删除这个图形标注？",()->{
                    snapshotUndo("图形");project.shapes.remove(sh);touch();showCanvasKeepSel();});
                else notify("删除工具：请点设备、连线、注释或图形");}
        }else if(toolMode.equals("note")){
            if(n!=null)editNote(n);
            else inputDialog("添加注释","注释内容","",text->{
                if(text.length()==0)return;
                Note note=new Note(project.nextId++,text,wx+18,wy-84);
                project.notes.add(note);touch();showCanvasKeepSel();
                if(canvas!=null){canvas.selNote=note.id;canvas.invalidate();}
                refreshSelPanel();});
        }else if(toolMode.equals("pdu")){
            if(d==null){pduDevicePicker(false);return;}
            if(pduFirst<0){pduFirst=d.id;
                if(canvas!=null){canvas.pduFirst=d.id;canvas.invalidate();}
                notify("PDU 源："+d.name+"，再点目标设备");refreshSelPanel();return;}
            if(pduFirst==d.id){pduFirst=-1;
                if(canvas!=null){canvas.pduFirst=-1;canvas.invalidate();}
                refreshSelPanel();return;}
            Device src=project.dev(pduFirst);pduFirst=-1;
            if(canvas!=null)canvas.pduFirst=-1;
            if(src!=null)runPdu(src,d);
        }else if(toolMode.equals("cpdu")){
            if(d==null){pduDevicePicker(true);return;}
            if(cpduFirst<0){cpduFirst=d.id;
                if(canvas!=null){canvas.pduFirst=d.id;canvas.invalidate();}
                notify("复杂 PDU 源："+d.name+"，再点目标设备");refreshSelPanel();return;}
            if(cpduFirst==d.id){cpduFirst=-1;
                if(canvas!=null){canvas.pduFirst=-1;canvas.invalidate();}
                refreshSelPanel();return;}
            Device src=project.dev(cpduFirst);cpduFirst=-1;
            if(canvas!=null)canvas.pduFirst=-1;
            if(src!=null)complexPduDialog(src,d);
        }
    }
    // Blank-canvas tap in PDU mode: keep the chosen source and offer
    // a device list (dense/low-zoom fallback), never drop the flow.
    void pduDevicePicker(boolean complex){
        if(project.devices.isEmpty()){notify("画布上还没有设备");return;}
        int first=complex?cpduFirst:pduFirst;
        String[] items=new String[project.devices.size()];
        Runnable[] acts=new Runnable[project.devices.size()];
        for(int i=0;i<project.devices.size();i++){
            Device dev=project.devices.get(i);
            items[i]=dev.name+"（"+typeName(dev.type)+"）"
                +(dev.id==first?" · 已选源":"");
            acts[i]=()->toolTap(dev,null,null,dev.x,dev.y);}
        menuDialog((complex?"复杂 PDU":"简单 PDU")
            +(first>=0?"：选目标设备":"：选源设备"),items,acts);}
    void complexPduDialog(Device src,Device dst){
        String[] protos={"ICMP（Ping）","TCP 80（HTTP）","UDP 53（DNS）",
            "TCP 23（Telnet）","UDP 67（DHCP）","TCP 自定义端口","UDP 自定义端口"};
        menuDialog("复杂 PDU："+src.name+" -> "+dst.name,protos,new Runnable[]{
            ()->runPdu(src,dst,"ICMP",0,true),
            ()->runPdu(src,dst,"TCP",80,true),
            ()->runPdu(src,dst,"UDP",53,true),
            ()->runPdu(src,dst,"TCP",23,true),
            ()->runPdu(src,dst,"UDP",67,true),
            ()->inputDialog("TCP 端口","端口号 1-65535","443",in->{
                int p=parsePort(in);if(p>0)runPdu(src,dst,"TCP",p,true);}),
            ()->inputDialog("UDP 端口","端口号 1-65535","161",in->{
                int p=parsePort(in);if(p>0)runPdu(src,dst,"UDP",p,true);})});
    }
    int parsePort(String in){
        try{int p=Integer.parseInt(in.trim());
            if(p<1||p>65535)throw new Exception();return p;}
        catch(Exception e){notify("端口应为 1-65535");return -1;}
    }
    void editNote(Note n){
        inputDialog("编辑注释","注释内容",n.text,text->{
            if(text.length()==0)return;
            n.text=text;touch();showCanvasKeepSel();
            if(canvas!=null){canvas.selNote=n.id;canvas.invalidate();}
            refreshSelPanel();});
    }
    // Simple/complex PDU execution + PDU List record + Event List data
    void runPdu(Device src,Device dst){runPdu(src,dst,"ICMP",0,false);}
    void runPdu(Device src,Device dst,String proto,int port,boolean complex){
        Engine eng=new Engine(project);
        SimResult r=complex?eng.complexPdu(src,dst,proto,port):eng.pdu(src,dst);
        simSrc=src;simDst=dst;simProto=proto;simPort=port;
        simEvents=eng.eventsFor(src,dst,proto,port);
        // zone 10 record in current scenario
        PduRecord rec=null;
        for(PduRecord x:project.pdus)
            if(x.scenario==project.curScenario&&x.src.equals(src.name)
                &&x.dst.equals(dst.name)&&x.proto.equals(proto)&&x.port==port)rec=x;
        if(rec==null){rec=new PduRecord(project.nextId++);
            rec.scenario=project.curScenario;rec.src=src.name;rec.dst=dst.name;
            rec.proto=proto;rec.port=port;rec.complex=complex;project.pdus.add(rec);}
        rec.fireCount++;rec.lastStatus=r.ok?"成功":"失败";
        rec.lastReason=r.reason;autosave();
        simPath.clear();
        for(String h:r.hops){Device hd=project.devByName(h);
            if(hd!=null&&(simPath.isEmpty()||simPath.get(simPath.size()-1)!=hd))simPath.add(hd);}
        if(simPath.isEmpty())simPath.add(src);
        simOk=r.ok;
        simTitle=(complex?"复杂 PDU ":"简单 PDU ")+src.name+" -> "+dst.name
            +(complex?"（"+proto+(port>0?" "+port:"")+"）":"");
        simSteps.clear();
        simSteps.add("源设备 "+src.name+" 发出 "+proto+" 报文");
        for(int i=1;i<simPath.size();i++)
            simSteps.add("第 "+i+" 跳：到达 "+simPath.get(i).name
                +(simPath.get(i)==dst?"（目标设备）":"（转发）"));
        if(r.natInfo.length()>0)simSteps.add(r.natInfo);
        simSteps.add(r.ok?("目标 "+dst.name+" 应答，PDU 成功："+r.reason)
            :("PDU 失败，断点："+r.reason));
        simIdx=0;
        if(simMode){refreshSimPanel();placeEnvelopeAtStep();}
        else{refreshSimPanel();animateEnvelope(0);}
        refreshPduPanel();refreshSelPanel();
    }
    void firePduRecord(PduRecord rec){
        Device src=project.devByName(rec.src),dst=project.devByName(rec.dst);
        if(src==null||dst==null){notify("源或目标设备已不存在");return;}
        runPdu(src,dst,rec.proto,rec.port,rec.complex);
    }
    void placeEnvelopeAtStep(){
        if(canvas==null||simPath.isEmpty())return;
        int devIdx=Math.min(simIdx,simPath.size()-1);
        Device d=simPath.get(devIdx);
        canvas.envOn=true;canvas.envOk=simOk||simIdx<simSteps.size()-1;
        canvas.envX=d.x;canvas.envY=d.y-78;canvas.invalidate();
    }
    void animateEnvelope(int seg){
        if(canvas==null||simPath.isEmpty())return;
        if(seg>=simPath.size()-1){
            Device last=simPath.get(simPath.size()-1);
            canvas.envOn=true;canvas.envOk=simOk;
            canvas.envX=last.x;canvas.envY=last.y-78;canvas.invalidate();
            statusMsg=simTitle+(simOk?"：成功":"：失败，点模拟模式看断点");statusUntil=System.currentTimeMillis()+3200;refreshHint();
            animHandler.postDelayed(()->{if(canvas!=null){canvas.envOn=false;canvas.invalidate();}},2600);
            return;
        }
        Device a=simPath.get(seg),b=simPath.get(seg+1);
        final int frames=14;
        for(int i=0;i<=frames;i++){final int fi=i;
            animHandler.postDelayed(()->{
                if(canvas==null)return;
                float t=fi/(float)frames;
                canvas.envOn=true;canvas.envOk=true;
                canvas.envX=a.x+(b.x-a.x)*t;
                canvas.envY=a.y+(b.y-a.y)*t-78;
                canvas.invalidate();
                if(fi==frames)animateEnvelope(seg+1);
            },(long)(fi*36L/Math.max(0.25f,simSpeed)));}
    }
    // v2.0 simulation panel: compact header (title+step chip+close icon),
    // icon-only 36dp playback, small tonal filter chips, dense wrapping
    // event rows, compact speed row. Total ~300dp cap (~35% of 852dp);
    // tray auto-collapses while open (applyContextSurfaces).
    View simIconBtn(String icon,boolean active,final Runnable act){
        ToolIconView iv=new ToolIconView(this,icon,dark,active?accent:text);
        iv.setBackground(active?round(accentSoft,10,0)
            :new RippleDrawable(ColorStateList.valueOf(accentSoft),null,round(0xFFFFFFFF,10,0)));
        iv.setLayoutParams(new LinearLayout.LayoutParams(dp(40),dp(40)));
        iv.setOnClickListener(v->act.run());
        return iv;
    }
    void refreshSimPanel(){
        if(simPanel==null)return;
        simPanel.removeAllViews();
        if(simSteps.isEmpty()&&!simMode){simPanel.setPadding(0,0,0,0);
            applyContextSurfaces();return;}
        simPanel.setPadding(dp(12),dp(2),dp(12),dp(4));
        // drag handle
        View handle=new View(this);handle.setBackground(round(border,2,0));
        LinearLayout.LayoutParams hlp=new LinearLayout.LayoutParams(dp(36),dp(4));
        hlp.gravity=Gravity.CENTER_HORIZONTAL;hlp.setMargins(0,0,0,dp(2));
        handle.setLayoutParams(hlp);simPanel.addView(handle);
        if(simSteps.isEmpty()){
            TextView hint=tv("模拟模式：用顶部 PDU/复杂PDU 工具发包，事件列表逐跳查看。",
                12,muted,false);
            hint.setPadding(dp(2),dp(2),dp(2),dp(4));simPanel.addView(hint);
            applyContextSurfaces();return;
        }
        // header: title + step chip + close icon
        LinearLayout head=row();head.setMinimumHeight(dp(32));
        TextView title=tv(simTitle,12.5f,text,true);
        title.setSingleLine(true);title.setEllipsize(null);
        title.setLayoutParams(new LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,1));
        head.addView(title);
        if(simMode){
            TextView chip=tv((simIdx+1)+"/"+simSteps.size(),11,accent,true);
            chip.setSingleLine(true);chip.setGravity(Gravity.CENTER);
            chip.setPadding(dp(8),dp(3),dp(8),dp(3));
            chip.setBackground(round(accentSoft,10,0));
            LinearLayout.LayoutParams clp=new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,ViewGroup.LayoutParams.WRAP_CONTENT);
            clp.setMargins(dp(6),0,dp(2),0);chip.setLayoutParams(clp);
            head.addView(chip);
        }
        head.addView(simIconBtn("close",false,()->{
            simSteps.clear();simPath.clear();simEvents.clear();simAuto=false;
            animHandler.removeCallbacksAndMessages(null);
            if(canvas!=null){canvas.envOn=false;canvas.invalidate();}
            refreshSimPanel();refreshHint();refreshSelPanel();}));
        simPanel.addView(head);
        if(simMode){
            // playback + step text + compact speed in one 40dp row
            LinearLayout play=row();play.setMinimumHeight(dp(40));
            play.addView(simIconBtn("prev",false,()->{simAuto=false;
                if(simIdx>0)simIdx--;placeEnvelopeAtStep();refreshSimPanel();}));
            play.addView(simIconBtn(simAuto?"pause":"play",simAuto,()->{
                if(simAuto){simAuto=false;refreshSimPanel();}
                else{simAuto=true;refreshSimPanel();autoStep();}}));
            play.addView(simIconBtn("next",false,()->{simAuto=false;
                if(simIdx<simSteps.size()-1)simIdx++;placeEnvelopeAtStep();refreshSimPanel();}));
            TextView step=tv(simSteps.get(simIdx),11.5f,
                simIdx==simSteps.size()-1?(simOk?success:danger):text,false);
            step.setSingleLine(false); // D-6 breakpoint text wraps in full
            step.setPadding(dp(8),0,dp(4),0);
            step.setLayoutParams(new LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,1));
            play.addView(step);
            simPanel.addView(play);
            // capture filter chips: small tonal toggles
            LinearLayout chips=row();
            for(String f:new String[]{"ARP","ICMP","TCP","UDP","DHCP","DNS","HTTP"}){
                boolean on=captureFilter.contains(f);
                TextView chip=tv(f,11,on?accent:muted,on);
                chip.setGravity(Gravity.CENTER);chip.setSingleLine(true);
                chip.setMinimumHeight(dp(40));
                chip.setPadding(0,dp(4),0,dp(4));
                chip.setBackground(on?round(accentSoft,UiTokens.RADIUS,accent):round(surface2,UiTokens.RADIUS,border));
                LinearLayout.LayoutParams clp=new LinearLayout.LayoutParams(
                    0,dp(40),1);
                clp.setMargins(dp(2),dp(2),dp(2),dp(2));chip.setLayoutParams(clp);
                chip.setOnClickListener(v->{
                    if(captureFilter.contains(f))captureFilter.remove(f);
                    else captureFilter.add(f);
                    refreshSimPanel();});
                chips.addView(chip);
            }
            simPanel.addView(chips);
            if(showEventList&&!simEvents.isEmpty()){
                LinearLayout evHead=row();evHead.setPadding(dp(2),dp(4),0,dp(2));
                TextView evT=tv("事件列表",11.5f,muted,true);evT.setSingleLine(true);
                evHead.addView(evT);
                TextView evHint=tv("点行看报文分层",11f,muted,false);
                evHint.setSingleLine(true);evHint.setPadding(dp(8),0,0,0);
                evHead.addView(evHint);
                simPanel.addView(evHead);
                LinearLayout evBox=col();
                int shown=0;
                for(Engine.SimEvent ev:simEvents){
                    if(!captureFilter.contains(ev.type))continue;
                    shown++;
                    LinearLayout r=row();r.setPadding(dp(2),dp(5),dp(2),dp(5));
                    r.setBackground(new RippleDrawable(ColorStateList.valueOf(accentSoft),null,round(0xFFFFFFFF,6,0)));
                    TextView tm=tv(String.format("%.3f",ev.time),11,muted,false);
                    tm.setSingleLine(true);
                    tm.setLayoutParams(new LinearLayout.LayoutParams(dp(44),
                        ViewGroup.LayoutParams.WRAP_CONTENT));
                    r.addView(tm);
                    TextView dv=tv(ev.device,11.5f,text,false);
                    dv.setSingleLine(true);
                    dv.setEllipsize(null);
                    dv.setLayoutParams(new LinearLayout.LayoutParams(0,
                        ViewGroup.LayoutParams.WRAP_CONTENT,0.9f));
                    r.addView(dv);
                    TextView tp=tv(ev.type,11,accent,true);
                    tp.setSingleLine(true);
                    tp.setLayoutParams(new LinearLayout.LayoutParams(dp(48),
                        ViewGroup.LayoutParams.WRAP_CONTENT));
                    r.addView(tp);
                    TextView info=tv(ev.info,11.5f,text,false);
                    info.setLayoutParams(new LinearLayout.LayoutParams(0,
                        ViewGroup.LayoutParams.WRAP_CONTENT,2.1f));
                    r.addView(info);
                    r.setOnClickListener(v->infoDialog(
                        "报文分层解析 · "+ev.type+" @ "+ev.device,ev.detail));
                    evBox.addView(r);evBox.addView(divider());
                }
                if(shown==0)evBox.addView(tv("（捕获过滤器已隐藏全部事件）",12,muted,false));
                ScrollView evScroll=new ScrollView(this);evScroll.addView(evBox);
                evScroll.setLayoutParams(new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,dp(128)));
                simPanel.addView(evScroll);
            }
            // compact speed row
            LinearLayout speedRow=row();speedRow.setMinimumHeight(dp(36));
            TextView sl=tv("模拟速度",11,muted,false);sl.setSingleLine(true);
            speedRow.addView(sl);
            SeekBar seek=new SeekBar(this);
            seek.setMax(3);seek.setProgress(simSpeed<0.75f?0:simSpeed<1.5f?1:simSpeed<3f?2:3);
            seek.setLayoutParams(new LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,1));
            TextView sv=tv(simSpeed+"x",11.5f,text,true);sv.setSingleLine(true);
            sv.setMinimumWidth(dp(36));sv.setGravity(Gravity.END);
            seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
                public void onProgressChanged(SeekBar sb,int prog,boolean fromUser){
                    simSpeed=new float[]{0.5f,1.0f,2.0f,4.0f}[prog];
                    sv.setText(simSpeed+"x");
                    getSharedPreferences("yutracer",MODE_PRIVATE).edit()
                        .putFloat("simSpeed",simSpeed).apply();}
                public void onStartTrackingTouch(SeekBar sb){}
                public void onStopTrackingTouch(SeekBar sb){}
            });
            speedRow.addView(seek);speedRow.addView(sv);
            simPanel.addView(speedRow);
        }else{
            TextView last=tv(simSteps.get(simSteps.size()-1),12,
                simOk?success:danger,false);
            last.setPadding(dp(2),0,dp(2),dp(2));simPanel.addView(last);
        }
        applyContextSurfaces();
    }
    void autoStep(){
        if(!simAuto||!simMode)return;
        if(simIdx>=simSteps.size()-1){simAuto=false;refreshSimPanel();return;}
        animHandler.postDelayed(()->{
            if(!simAuto)return;
            simIdx++;placeEnvelopeAtStep();refreshSimPanel();autoStep();
        },(long)(1100/Math.max(0.25f,simSpeed)));
    }
    // Bottom blue bar fits 360dp: 时间 + 重置 + PDU列表 + 实时/模拟
    // (weighted segmented control, nothing truncated)
    View buildStatusRow(){
        LinearLayout bar=row();bar.setBackground(barBg());
        bar.setMinimumHeight(dp(48));
        bar.setPadding(dp(8),dp(4),dp(8),dp(4));
        timerView=tv("时间 "+fmtTime(elapsedSec),12,muted,false);
        fitLabel(timerView,92);bar.addView(timerView);
        startTimer();
        ToolIconView reset=new ToolIconView(this,"reset",dark,muted);
        reset.setBackground(round(surface2,12,0));
        // v1.9.1: fixed 34dp box. WRAP_CONTENT here made the icon measure
        // to the whole remaining height, stretching the status bar over
        // the canvas (tray jumped to top, giant blue panel).
        LinearLayout.LayoutParams rlp=new LinearLayout.LayoutParams(dp(40),dp(40));
        rlp.setMargins(dp(6),0,dp(6),0);reset.setLayoutParams(rlp);
        reset.setOnClickListener(v->{elapsedSec=0;
            if(timerView!=null)timerView.setText("时间 "+fmtTime(0));});
        bar.addView(reset);
        TextView pduT=statusTab("PDU列表",showPduList);
        pduT.setOnClickListener(v->{showPduList=!showPduList;refreshPduPanel();
            showCanvasKeepSel();});
        bar.addView(pduT);
        LinearLayout seg=row();
        seg.setBackground(round(surface2,UiTokens.RADIUS,0));
        seg.setPadding(dp(2),dp(2),dp(2),dp(2));
        TextView rt=statusSeg("实时",!simMode);
        rt.setOnClickListener(v->{if(simMode){simMode=false;simAuto=false;showCanvasKeepSel();}});
        TextView sm=statusSeg("模拟",simMode);
        sm.setOnClickListener(v->{if(!simMode){simMode=true;showCanvasKeepSel();}});
        seg.addView(rt);seg.addView(sm);
        LinearLayout.LayoutParams segLp=new LinearLayout.LayoutParams(0,
            ViewGroup.LayoutParams.WRAP_CONTENT,1);
        segLp.setMargins(dp(6),0,0,0);seg.setLayoutParams(segLp);
        bar.addView(seg);
        return bar;
    }
    TextView statusTab(String label,boolean sel){
        TextView t=tv(label,12,sel?accent:muted,sel);
        t.setGravity(Gravity.CENTER);t.setSingleLine(true);
        t.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);
        t.setPadding(dp(8),0,dp(8),0);t.setMinimumHeight(dp(40));
        t.setLayoutParams(new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,dp(40)));
        t.setBackground(sel?round(accentSoft,12,0):round(surface2,12,0));
        return t;
    }
    TextView statusSeg(String label,boolean sel){
        TextView t=tv(label,12,sel?accent:muted,sel);
        t.setGravity(Gravity.CENTER);t.setSingleLine(true);
        t.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);
        t.setPadding(0,0,0,0);
        t.setBackground(sel?round(surface,UiTokens.RADIUS,0):null);
        t.setLayoutParams(new LinearLayout.LayoutParams(0,dp(UiTokens.SEG_DP),1));
        return t;
    }
    String statusStripText(){
        if(placement.hasPending())return placement.hint()+"（点提示条取消）";
        if(linkMode)return "连线：依次点两台设备（"+cableLabel(cableChoice)+"）";
        if(trayCat.equals("连接线"))return "选一种线缆，再依次点两台设备";
        return "点型号选中，再点击画布放置";
    }
    // PDU 列表面板：场景选择 + 新建/删除 + 表格（纵向滚动）
    void refreshPduPanel(){
        if(pduPanel==null)return;
        pduPanel.removeAllViews();
        if(!showPduList){pduPanel.setPadding(0,0,0,0);applyContextSurfaces();return;}
        pduPanel.setPadding(dp(10),dp(2),dp(10),dp(4));
        pduPanel.addView(divider());
        LinearLayout head=row();
        TextView title=tv("PDU 列表",13,text,true);title.setSingleLine(true);
        head.addView(title);
        TextView scen=tv("场景 "+project.curScenario+" ▾",12.5f,accent,true);
        scen.setSingleLine(true);scen.setPadding(dp(10),dp(4),dp(10),dp(4));
        scen.setBackground(round(surface2,8,border));
        scen.setOnClickListener(v->{
            String[] items=new String[project.scenarioCount];
            Runnable[] acts=new Runnable[project.scenarioCount];
            for(int i=0;i<project.scenarioCount;i++){final int idx=i;
                items[i]="场景 "+i;
                acts[i]=()->{project.curScenario=idx;autosave();refreshPduPanel();};}
            menuDialog("选择场景",items,acts);});
        LinearLayout.LayoutParams slp=new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.setMargins(dp(8),0,dp(4),0);scen.setLayoutParams(slp);
        head.addView(scen);
        View spacer=new View(this);
        spacer.setLayoutParams(new LinearLayout.LayoutParams(0,dp(1),1));
        head.addView(spacer);
        Button newSc=toolBtn("新建",false);
        newSc.setOnClickListener(v->{project.scenarioCount++;
            project.curScenario=project.scenarioCount-1;autosave();refreshPduPanel();
            notify("已新建场景 "+project.curScenario);});
        Button delSc=toolBtn("删除",false);
        delSc.setOnClickListener(v->{
            if(project.scenarioCount<=1){notify("至少保留一个场景");return;}
            confirmDialog("删除场景","删除场景 "+project.curScenario+" 及其 PDU 记录？",()->{
                int cur=project.curScenario;
                project.pdus.removeIf(r->r.scenario==cur);
                for(PduRecord r:project.pdus)if(r.scenario>cur)r.scenario--;
                project.scenarioCount--;
                project.curScenario=Math.max(0,cur-1);
                autosave();refreshPduPanel();});});
        Button toggle=toolBtn("收起",false);
        toggle.setOnClickListener(v->{showPduList=false;refreshPduPanel();showCanvasKeepSel();});
        head.addView(newSc);head.addView(delSc);head.addView(toggle);
        pduPanel.addView(head);
        LinearLayout hdr=row();hdr.setPadding(0,dp(4),0,dp(2));
        String[] cols={"发送","状态","源设备","目标设备"};
        float[] ws={0.9f,1.7f,1.4f,1.6f};
        for(int i=0;i<cols.length;i++){
            TextView c=tv(cols[i],11,muted,true);c.setSingleLine(true);
            c.setLayoutParams(new LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,ws[i]));
            hdr.addView(c);
        }
        pduPanel.addView(hdr);
        LinearLayout rows=col();int shown=0;
        for(PduRecord rec:project.pdus){
            if(rec.scenario!=project.curScenario)continue;
            shown++;
            LinearLayout r=row();r.setPadding(0,dp(3),0,dp(3));
            Button fire=toolBtn("发送",true);
            fire.setLayoutParams(new LinearLayout.LayoutParams(0,dp(40),ws[0]));
            fire.setOnClickListener(v->firePduRecord(rec));
            r.addView(fire);
            boolean ok=rec.lastStatus.startsWith("成功")||rec.lastStatus.startsWith("Successful");
            boolean failed=rec.lastStatus.startsWith("失败")||rec.lastStatus.startsWith("Failed");
            TextView st=tv(ok?"成功":(failed?"失败":rec.lastStatus),11.5f,ok?success:(failed?danger:muted),ok||failed);
            wrapLabel(st,2);st.setMinimumHeight(dp(40));
            st.setGravity(Gravity.CENTER_VERTICAL);
            st.setPadding(dp(6),0,dp(2),0);
            st.setLayoutParams(new LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,ws[1]));
            st.setOnClickListener(v->infoDialog("PDU 结果",
                rec.src+" -> "+rec.dst+"（"+rec.proto+(rec.port>0?" "+rec.port:"")+"）\n"
                +"状态："+rec.lastStatus+"\n原因："+rec.lastReason+"\n已发送 "+rec.fireCount+" 次"));
            r.addView(st);
            TextView srcT=tv(rec.src,11.5f,text,false);wrapLabel(srcT,2);
            srcT.setLayoutParams(new LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,ws[2]));
            r.addView(srcT);
            TextView dstT=tv(rec.dst+(rec.complex?" ·"+rec.proto+(rec.port>0?rec.port:""):""),
                11.5f,text,false);
            wrapLabel(dstT,2);
            dstT.setLayoutParams(new LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,ws[3]));
            r.addView(dstT);
            rows.addView(r);rows.addView(divider());
        }
        if(shown==0)rows.addView(tv("本场景暂无 PDU，用顶部 PDU/复杂工具发包后会出现在这里。",
            12,muted,false));
        ScrollView sc=new ScrollView(this);sc.addView(rows);
        sc.setLayoutParams(new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,dp(120)));
        pduPanel.addView(sc);
        applyContextSurfaces();
    }
    // PT Physical view hierarchy: 城市 -> 大楼 -> 配线间/机柜 (real devices)
    void showPhysical(){
        page="physical";applyTheme();
        LinearLayout root=col();root.setBackgroundColor(bg);
        root.addView(blueAppBar("物理视图",true,null));
        LinearLayout segRow=row();segRow.setPadding(dp(12),dp(8),dp(12),dp(2));
        LinearLayout seg=row();seg.setBackground(round(surface2,UiTokens.RADIUS,border));
        seg.setPadding(dp(2),dp(2),dp(2),dp(2));
        TextView lg=segTab("逻辑",false);lg.setTextColor(muted);
        lg.setOnClickListener(v->showCanvas());
        TextView ph=segTab("物理",true);
        seg.addView(lg);seg.addView(ph);segRow.addView(seg);
        root.addView(segRow);
        // breadcrumb levels
        LinearLayout crumbs=row();crumbs.setPadding(dp(10),dp(6),dp(10),dp(2));
        String[] levels={"城市","大楼","配线间/机柜"};
        for(int i=0;i<levels.length;i++){
            final int lv=i;boolean sel=physLevel==i;
            TextView c=tv((i>0?"› ":"")+levels[i],12,sel?accent:muted,sel);
            c.setSingleLine(true);c.setPadding(dp(8),dp(5),dp(8),dp(5));
            c.setGravity(Gravity.CENTER);c.setMinimumHeight(dp(40));
            c.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,dp(40)));
            c.setBackground(sel?round(accentSoft,8,0):null);
            c.setOnClickListener(v->{physLevel=lv;showPhysical();});
            crumbs.addView(c);
        }
        root.addView(hScroll(crumbs));
        LinearLayout body=col();body.setPadding(0,dp(4),0,dp(20));
        Engine eng=new Engine(project);
        if(physLevel==0){
            LinearLayout c=card();
            c.addView(tv("城市",17,text,true));
            c.addView(tv("1 栋大楼 · "+project.devices.size()+" 台设备 · "
                +project.links.size()+" 条连线",13,muted,false));
            Button enter=btn("进入大楼",true);
            enter.setOnClickListener(v->{physLevel=1;showPhysical();});
            c.addView(enter);body.addView(c);
        }else if(physLevel==1){
            LinearLayout c=card();
            c.addView(tv("大楼",17,text,true));
            c.addView(tv("1 个配线间，网络设备上机柜，终端设备在办公区。",
                13,muted,false));
            Button enter=btn("进入配线间",true);
            enter.setOnClickListener(v->{physLevel=2;showPhysical();});
            c.addView(enter);body.addView(c);
            TextView h=tv("办公区终端设备",15,accent,true);
            h.setPadding(dp(14),dp(10),dp(14),dp(2));body.addView(h);
            boolean any=false;
            for(Device d:project.devices){
                if(!d.isEnd())continue;any=true;
                body.addView(physicalDeviceRow(d,eng));
            }
            if(!any)body.addView(emptyCard("暂无终端设备","回逻辑工作区从底部「终端设备」添加。"));
        }else{
            TextView h=tv("机柜（网络设备）",15,accent,true);
            h.setPadding(dp(14),dp(8),dp(14),dp(2));body.addView(h);
            boolean any=false;int slot=1;
            for(Device d:project.devices){
                boolean isNet=!d.isEnd();
                if(!isNet)continue;any=true;
                LinearLayout rack=card();rack.setPadding(dp(12),dp(8),dp(12),dp(8));
                TextView slotT=tv("U"+(slot++)+" · "+d.model(),11,muted,true);
                rack.addView(slotT);
                rack.addView(physicalDeviceInner(d,eng));
                body.addView(rack);
            }
            if(!any)body.addView(emptyCard("机柜为空","回逻辑工作区从底部「路由器/交换机」添加。"));
            TextView h2=tv("连接线缆",15,accent,true);
            h2.setPadding(dp(14),dp(12),dp(14),dp(2));body.addView(h2);
            if(project.links.isEmpty())body.addView(emptyCard("暂无连线","回逻辑工作区在「连接线」里选线缆连线。"));
            for(Link l:project.links){
                Device a=project.dev(l.aDev),b=project.dev(l.bDev);
                if(a==null||b==null)continue;
                LinearLayout c=card();LinearLayout r=row();
                IconView icon=new IconView(this,l.cable,dark);
                icon.setLayoutParams(new LinearLayout.LayoutParams(dp(40),dp(40)));
                r.addView(icon);
                TextView info=tv(a.name+" "+Cli.shortIf(l.aIf)+" - "+b.name+" "+Cli.shortIf(l.bIf)
                    +"\n"+CanvasView.cableName(l.cable)+" · "
                    +(eng.linkUp(l)?"已连通":"未连通："+eng.linkDownReason(l)),13,text,false);
                info.setPadding(dp(10),0,0,0);r.addView(info);c.addView(r);body.addView(c);
            }
        }
        root.addView(scroll(body),new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,0,1));
        setRoot(root);
    }
    View physicalDeviceRow(Device d,Engine eng){
        LinearLayout c=card();c.addView(physicalDeviceInner(d,eng));return c;
    }
    View physicalDeviceInner(Device d,Engine eng){
        int up=0,total=0;
        for(Iface f:d.ifaces){if(f.parent.length()>0)continue;total++;if(f.up)up++;}
        Iface f=d.firstIpIface();
        LinearLayout r=row();
        IconView icon=new IconView(this,d.type,dark);
        icon.setLayoutParams(new LinearLayout.LayoutParams(dp(42),dp(42)));
        r.addView(icon);
        TextView info=tv(d.name+" · "+d.model()+" "+typeName(d.type)
            +"\n"+(f!=null?f.ip:"未配置 IP")+" · 接口 "+up+"/"+total+" 开启"
            +" · MAC "+d.mac(),13,text,false);
        info.setPadding(dp(10),0,dp(8),0);
        info.setLayoutParams(new LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,1));
        r.addView(info);
        Button open=toolBtn("打开",false);
        open.setOnClickListener(v->openDevice(d));r.addView(open);
        return r;
    }
    View emptyCard(String title,String desc){
        LinearLayout c=card();c.addView(tv(title,15,text,true));
        c.addView(tv(desc,13,muted,false));return c;
    }

    // primary open action for a device (double-tap icon or 打开 button)
    void openDevice(Device d){
        dialogDev=d;configSel="全局设置";
        devTab=d.isEnd()?"桌面":(d.type==DevType.HUB?"物理":"命令行");
        showDevice(d);
    }
    // PT device dialog: title=name, tabs Physical / Config / CLI(or Desktop) / Attributes
    void showDevice(Device d){draftScope=devScope(d)+":"+configSel;
        if(toolNavGuard)return;
        page="device";dialogDev=d;applyTheme();
        LinearLayout root=col();root.setBackgroundColor(bg);
        LinearLayout titleBar=row();titleBar.setBackground(barBg());
        titleBar.setMinimumHeight(dp(44));
        titleBar.setPadding(dp(10),dp(4),dp(4),dp(4));
        IconView icon=new IconView(this,d.type,dark);
        icon.setLayoutParams(new LinearLayout.LayoutParams(dp(30),dp(30)));
        titleBar.addView(icon);
        TextView title=tv(d.name+"  ·  "+d.model()+" "+typeName(d.type),14.5f,text,true);
        title.setSingleLine(true);title.setEllipsize(null);
        title.setPadding(dp(8),0,dp(8),0);
        title.setLayoutParams(new LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,1));
        titleBar.addView(title);
        ToolIconView close=new ToolIconView(this,"close",dark,muted);
        close.setLayoutParams(new LinearLayout.LayoutParams(dp(40),dp(40)));
        close.setBackground(circleRipple());
        close.setOnClickListener(v->showCanvas());
        titleBar.addView(close);root.addView(titleBar);
        String[] tabs=d.isEnd()?new String[]{"物理","配置","桌面","属性"}
            :new String[]{"物理","配置","命令行","属性"};
        LinearLayout tabRow=row();tabRow.setBackgroundColor(surface);
        tabRow.setPadding(dp(6),dp(6),dp(6),0);
        for(String t:tabs){
            boolean sel=devTab.equals(t);
            TextView tab=tv(t,13.5f,sel?accent:muted,sel);
            tab.setGravity(Gravity.CENTER);tab.setSingleLine(true);
            tab.setPadding(0,dp(8),0,dp(8));
            tab.setBackground(sel?round(accentSoft,8,border):null);
            tab.setLayoutParams(new LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,1));
            tab.setOnClickListener(v->{devTab=t;showDevice(d);});
            tabRow.addView(tab);
        }
        root.addView(tabRow);root.addView(divider());
        View content;
        if(devTab.equals("物理"))content=devicePhysicalBody(d);
        else if(devTab.equals("配置"))content=deviceConfigBody(d);
        else if(devTab.equals("命令行")){cliDev=d;cli=new Cli(project,d);
            termHist.clear();histIdx=-1;content=buildTerminal(true);}
        else if(devTab.equals("桌面"))content=deviceDesktopBody(d);
        else content=deviceAttributesBody(d);
        root.addView(content,new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,0,1));
        setRoot(root);
    }
    View devicePhysicalBody(Device d){
        LinearLayout body=col();body.setPadding(0,dp(4),0,dp(12));
        LinearLayout head=card();LinearLayout hr=row();
        IconView icon=new IconView(this,d.type,dark);
        icon.setLayoutParams(new LinearLayout.LayoutParams(dp(56),dp(56)));
        hr.addView(icon);
        TextView info=tv(d.model()+"\n"+d.name+" · "+typeName(d.type)
            +"\nMAC "+d.mac(),14,text,false);
        info.setPadding(dp(12),0,0,0);hr.addView(info);head.addView(hr);
        head.addView(tv("前面板接口",12,muted,false));
        body.addView(head);
        Engine eng=new Engine(project);
        for(Iface f:d.ifaces){
            LinearLayout c=card();LinearLayout r=row();
            Link l=project.linkOf(d.id,f.parent.length()>0?f.parent:f.name);
            String peer="未连线";
            if(l!=null){int oid=l.aDev==d.id?l.bDev:l.aDev;Device od=project.dev(oid);
                peer="-> "+(od!=null?od.name:"?")+" "+Cli.shortIf(l.aDev==d.id?l.bIf:l.aIf)
                    +(eng.linkUp(l)?" 已连通":" 未连通");}
            TextView info2=tv(f.name+(f.hasIp()?"\n"+f.ip+"/"+Ip.prefixLen(f.mask):"")
                +"\n"+peer,13,text,false);
            info2.setLayoutParams(new LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,1));
            r.addView(info2);
            Button toggle=toolBtn(f.up?"已开启":"已关闭",false);
            toggle.setTextColor(f.up?success:muted);
            toggle.setOnClickListener(v->{f.up=!f.up;autosave();showDevice(d);
                notify(f.name+(f.up?" 已开启（no shutdown）":" 已关闭（shutdown）"));});
            r.addView(toggle);c.addView(r);body.addView(c);
        }
        return scroll(body);
    }
    // PT Mobile Config tab: left GLOBAL/INTERFACE list, right form.
    // Every control really writes engine state (port status, bandwidth,
    // duplex, IP/mask, hostname, routing algorithm toggles).
    View deviceConfigBody(Device d){
        // Mobile stacked config: horizontal chip row (全局/算法/接口，
        // scrollable) on top, full-width form below. No narrow columns.
        LinearLayout mid=col();
        LinearLayout chips=row();chips.setPadding(dp(10),dp(6),dp(10),dp(2));
        String[] globals={"全局设置","算法设置"};
        for(String g:globals){
            boolean sel=configSel.equals(g);
            TextView item=tv(g,13,sel?0xFFFFFFFF:text,sel);item.setSingleLine(true);
            item.setGravity(Gravity.CENTER);
            item.setPadding(dp(12),0,dp(12),0);item.setMinimumHeight(dp(UiTokens.SEG_DP));
            item.setBackground(sel?round(accentFill,UiTokens.RADIUS,0):round(surface,UiTokens.RADIUS,border));
            LinearLayout.LayoutParams ilp=new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,ViewGroup.LayoutParams.WRAP_CONTENT);
            ilp.setMargins(dp(3),0,dp(3),0);item.setLayoutParams(ilp);
            item.setOnClickListener(v->{configSel=g;showDevice(d);});
            chips.addView(item);
        }
        for(Iface f:d.ifaces){
            if(f.parent.length()>0)continue;
            boolean sel=configSel.equals(f.name);
            TextView item=tv(Cli.shortIf(f.name),12.5f,sel?0xFFFFFFFF:text,sel);
            item.setSingleLine(true);item.setGravity(Gravity.CENTER);
            item.setPadding(dp(10),0,dp(10),0);item.setMinimumHeight(dp(UiTokens.SEG_DP));
            item.setBackground(sel?round(accentFill,UiTokens.RADIUS,0):round(surface,UiTokens.RADIUS,border));
            LinearLayout.LayoutParams ilp=new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,ViewGroup.LayoutParams.WRAP_CONTENT);
            ilp.setMargins(dp(3),0,dp(3),0);item.setLayoutParams(ilp);
            item.setOnClickListener(v->{configSel=f.name;showDevice(d);});
            chips.addView(item);
        }
        mid.addView(hScroll(chips));
        LinearLayout right=col();right.setPadding(dp(14),dp(6),dp(14),dp(12));
        Iface selIf=d.iface(configSel);
        if(selIf!=null&&selIf.parent.length()==0){
            right.addView(tv(selIf.name,15,text,true));
            // Port Status switch
            LinearLayout ps=row();ps.setMinimumHeight(dp(46));ps.setBackground(flatBg());
            TextView psL=tv("端口状态",13.5f,text,false);psL.setSingleLine(true);
            psL.setLayoutParams(new LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,1));
            ps.addView(psL);
            Switch sw=styledSwitch();sw.setMinimumHeight(dp(40));sw.setChecked(selIf.up);
            sw.setOnCheckedChangeListener((b,checked)->{selIf.up=checked;autosave();
                notify(selIf.name+(checked?" 已开启（no shutdown）":" 已关闭（shutdown）"));});
            ps.addView(sw);right.addView(ps);
            // Bandwidth / Duplex dropdowns (cycle buttons with real values)
            right.addView(configDropdown("带宽",selIf.bandwidth,
                new String[]{"自动","10 Mbps","100 Mbps","1000 Mbps"},
                v->{selIf.bandwidth=v;autosave();showDevice(d);}));
            right.addView(configDropdown("双工模式",selIf.duplex,
                new String[]{"自动","全双工","半双工"},
                v->{selIf.duplex=v;autosave();showDevice(d);}));
            if(d.type==DevType.SWITCH&&!selIf.name.startsWith("Vlan")){
                right.addView(configDropdown("交换端口模式",
                    "trunk".equals(selIf.swMode)?"中继（Trunk）":"访问（Access）",
                    new String[]{"访问（Access）","中继（Trunk）"},
                    v->{selIf.swMode=v.startsWith("中继")?"trunk":"access";autosave();showDevice(d);}));
                if(!"trunk".equals(selIf.swMode))
                    right.addView(configDropdown("访问 VLAN",""+selIf.accessVlan,
                        vlanChoices(d),
                        v->{selIf.accessVlan=Integer.parseInt(v);autosave();showDevice(d);}));
            }
            TextView ipL=tv("IP 地址",13,muted,false);ipL.setPadding(0,dp(10),0,0);
            right.addView(ipL);
            EditText ipE=input("如 192.168.1.1",selIf.ip);right.addView(ipE);
            TextView maskL=tv("子网掩码",13,muted,false);right.addView(maskL);
            EditText maskE=input("如 255.255.255.0",
                selIf.mask.length()>0?selIf.mask:"255.255.255.0");right.addView(maskE);
            Button save=btn("保存接口配置",true);
            save.setOnClickListener(v->{
                String ip=ipE.getText().toString().trim();
                String mask=maskE.getText().toString().trim();
                if(ip.length()>0&&!Ip.valid(ip)){notify("IP 地址格式错误");return;}
                if(ip.length()>0){String he=Ip.hostError(ip,mask.length()>0?mask:"255.255.255.0");
                    if(he.length()>0){notify(he);return;}}
                selIf.ip=ip;selIf.mask=mask;if(ip.length()>0)selIf.up=true;
                autosave();showDevice(d);notify(selIf.name+" 已保存");});
            LinearLayout sw2=row();addWeighted(sw2,save);right.addView(sw2);
            Link l=project.linkOf(d.id,selIf.name);
            if(l!=null){int oid=l.aDev==d.id?l.bDev:l.aDev;Device od=project.dev(oid);
                right.addView(tv("连线：-> "+(od!=null?od.name:"?")+" "
                    +Cli.shortIf(l.aDev==d.id?l.bIf:l.aIf)+"（"
                    +CanvasView.cableName(l.cable)+"）",12.5f,muted,false));}
        }else if(configSel.equals("算法设置")){
            right.addView(tv("算法设置",15,text,true));
            if(d.isRouterLike()){
                right.addView(configSwitch("RIP 动态路由",d.ripOn,
                    v->{d.ripOn=v;autosave();showDevice(d);}));
                right.addView(configSwitch("OSPF 动态路由",d.ospfOn,
                    v->{d.ospfOn=v;autosave();showDevice(d);}));
                right.addView(tv("宣告网段在 CLI 中配置：router rip / network，"
                    +"router ospf 1 / network … area 0。开关与 CLI 状态一致。",
                    12.5f,muted,false));
                Button goCli=btn("打开命令行",true);
                goCli.setOnClickListener(v->{devTab="命令行";showDevice(d);});
                LinearLayout gw=row();addWeighted(gw,goCli);right.addView(gw);
            }else if(d.type==DevType.SWITCH){
                right.addView(tv("VLAN："+d.vlans,13,text,false));
                Button addVlan=btn("新建 VLAN",false);
                addVlan.setOnClickListener(v->inputDialog("新建 VLAN","VLAN 号，如 10","",in->{
                    try{int id=Integer.parseInt(in);if(id<1||id>4094)throw new Exception();
                        d.vlans.put(id,"VLAN"+id);autosave();showDevice(d);
                        notify("VLAN "+id+" 已创建");}
                    catch(Exception e){notify("VLAN 号应为 1-4094");}}));
                LinearLayout gw=row();addWeighted(gw,addVlan);right.addView(gw);
            }else{
                right.addView(tv("该设备无路由算法设置。",13,muted,false));
            }
        }else{ // Settings
            right.addView(tv("全局设置",15,text,true));
            TextView nameL=tv("显示名称 / 主机名",13,muted,false);
            nameL.setPadding(0,dp(10),0,0);right.addView(nameL);
            EditText nameE=input("设备名称",d.name);right.addView(nameE);
            if(d.isEnd()){
                TextView gwL=tv("默认网关",13,muted,false);right.addView(gwL);
                EditText gwE=input("如 192.168.1.1（可空）",d.gateway);right.addView(gwE);
                TextView dnsL=tv("DNS 服务器",13,muted,false);right.addView(dnsL);
                EditText dnsE=input("如 192.168.1.10（可空）",d.dns);right.addView(dnsE);
                LinearLayout modes=row();
                Button staticB=btn("静态 IP",!"dhcp".equals(d.pcMode));
                Button dhcpB=btn("DHCP 自动","dhcp".equals(d.pcMode));
                staticB.setOnClickListener(v->{d.pcMode="static";autosave();showDevice(d);});
                dhcpB.setOnClickListener(v->{d.pcMode="dhcp";autosave();showDevice(d);});
                addWeighted(modes,staticB);addWeighted(modes,dhcpB);right.addView(modes);
                if("dhcp".equals(d.pcMode)){
                    Button get=btn("获取 IP 地址（DHCP）",true);
                    get.setOnClickListener(v->{String msg=new Engine(project).dhcpRequest(d);
                        autosave();notify(msg);showDevice(d);});
                    LinearLayout gw2=row();addWeighted(gw2,get);right.addView(gw2);
                }
                Button save=btn("保存设置",true);
                save.setOnClickListener(v->{
                    String nm=nameE.getText().toString().trim().replace(" ","_");
                    if(nm.length()>0){Device exist=project.devByName(nm);
                        if(exist!=null&&exist!=d){notify("名称已存在");return;}
                        d.name=nm;}
                    d.gateway=gwE.getText().toString().trim();
                    d.dns=dnsE.getText().toString().trim();
                    autosave();showDevice(d);notify("已保存");});
                LinearLayout sw2=row();addWeighted(sw2,save);right.addView(sw2);
            }else{
                Button save=btn("保存设置",true);
                save.setOnClickListener(v->{
                    String nm=nameE.getText().toString().trim().replace(" ","_");
                    if(nm.length()>0){Device exist=project.devByName(nm);
                        if(exist!=null&&exist!=d){notify("名称已存在");return;}
                        d.name=nm;}
                    autosave();showDevice(d);notify("已保存");});
                LinearLayout sw2=row();addWeighted(sw2,save);right.addView(sw2);
                if(d.type==DevType.WIRELESS||d.type==DevType.AP){
                    Button wc=btn("无线配置（SSID/信道/加密）",false);
                    wc.setOnClickListener(v->showWirelessConfig(d));
                    LinearLayout gw=row();addWeighted(gw,wc);right.addView(gw);
                }
                if(d.type==DevType.HUB)
                    right.addView(tv("集线器无需配置，连线即可共享介质转发。",13,muted,false));
            }
        }
        mid.addView(scroll(right),new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,0,1));
        return mid;
    }
    String[] vlanChoices(Device d){
        ArrayList<String> out=new ArrayList<String>();
        for(Integer v:d.vlans.keySet())out.add(""+v);
        if(out.isEmpty())out.add("1");
        return out.toArray(new String[0]);
    }
    interface StrCb{void onPick(String v);}
    View configDropdown(String label,String value,String[] options,StrCb cb){
        LinearLayout r=row();r.setMinimumHeight(dp(46));r.setBackground(flatBg());
        TextView l=tv(label,13.5f,text,false);l.setSingleLine(true);
        l.setLayoutParams(new LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,1));
        r.addView(l);
        TextView v=tv(value+"  ▾",13,accent,false);v.setSingleLine(true);
        v.setPadding(dp(10),dp(5),dp(10),dp(5));v.setMinimumHeight(dp(34));v.setGravity(Gravity.CENTER);
        v.setBackground(round(surface2,8,border));
        v.setOnClickListener(x->{
            Runnable[] acts=new Runnable[options.length];
            for(int i=0;i<options.length;i++){final String o=options[i];
                acts[i]=()->cb.onPick(o);}
            menuDialog(label,options,acts);});
        r.addView(v);
        return r;
    }
    interface BoolCb{void onToggle(boolean v);}
    View configSwitch(String label,boolean on,BoolCb cb){
        LinearLayout r=row();r.setMinimumHeight(dp(UiTokens.SWITCH_ROW_DP));
        r.setBackground(flatBg());
        TextView l=tv(label,13.5f,text,false);l.setSingleLine(true);
        l.setLayoutParams(new LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,1));
        r.addView(l);
        Switch sw=styledSwitch();sw.setMinimumHeight(dp(40));sw.setChecked(on);
        sw.setOnCheckedChangeListener((b,checked)->cb.onToggle(checked));
        r.addView(sw);
        return r;
    }
    View deviceDesktopBody(Device d){
        LinearLayout body=col();body.setBackgroundColor(surface);
        body.setPadding(dp(14),dp(8),dp(14),dp(12));
        Iface f=d.iface("FastEthernet0");
        LinearLayout head=col();head.setPadding(0,0,0,dp(6));
        head.addView(tv(d.name+" 桌面",compact?15:16,text,true));
        head.addView(tv(f!=null&&f.hasIp()?("IP "+f.ip+" / "+f.mask+"\n网关 "
            +(d.gateway.length()>0?d.gateway:"未配置")+" · DNS "
            +(d.dns.length()>0?d.dns:"未配置")
            +(d.wifiSsid.length()>0?"\n无线："+d.wifiSsid:""))
            :"尚未配置 IP，先打开「IP配置」",compact?12:12.5f,muted,false));
        body.addView(head);body.addView(divider());
        // PT Desktop app grid: every icon is a real working app
        Object[][] apps={
            {"ipcfg","IP配置",(Runnable)()->showPcConfig(d)},
            {"term","命令提示符",(Runnable)()->showPcTerm(d)},
            {"web","Web浏览器",(Runnable)()->showBrowser(d)},
            {"mail","电子邮件",(Runnable)()->showMail(d)},
            {"ftp","FTP客户端",(Runnable)()->showFtp(d)},
            {"console","终端",(Runnable)()->showConsole(d)},
            {"wifi","无线连接",(Runnable)()->showWifi(d)},
            {"traffic","流量生成器",(Runnable)()->showTraffic(d)},
            {"text","文本编辑器",(Runnable)()->showTextEditor(d)},
            {"key","AAA认证",(Runnable)()->showAaa(d)},
        };
        if(d.type==DevType.SERVER){
            Object[][] srvApps={{"service","服务配置",(Runnable)()->showServerConfig(d)}};
            Object[][] merged=new Object[apps.length+1][];
            merged[0]=srvApps[0];System.arraycopy(apps,0,merged,1,apps.length);
            apps=merged;
        }
        LinearLayout grid=col();grid.setPadding(0,dp(10),0,0);
        int cols=compact?4:3;
        for(int i=0;i<apps.length;i+=cols){
            LinearLayout r=row();
            for(int j=0;j<cols;j++){
                if(i+j>=apps.length){View sp=new View(this);
                    sp.setLayoutParams(new LinearLayout.LayoutParams(0,dp(1),1));r.addView(sp);continue;}
                Object[] app=apps[i+j];
                LinearLayout tile=col();tile.setGravity(Gravity.CENTER_HORIZONTAL);
                tile.setBackground(new RippleDrawable(ColorStateList.valueOf(accentSoft),null,round(0xFFFFFFFF,12,0)));
                tile.setPadding(dp(2),dp(6),dp(2),dp(4));
                tile.setMinimumHeight(dp(60));
                ToolIconView iv=new ToolIconView(this,(String)app[0],dark,accent);
                int dsz=compact?22:30;
                LinearLayout.LayoutParams div=new LinearLayout.LayoutParams(dp(dsz),dp(dsz));
                div.gravity=Gravity.CENTER_HORIZONTAL;iv.setLayoutParams(div);
                tile.addView(iv);
                TextView lb=tv((String)app[1],compact?10.5f:12f,text,false);lb.setSingleLine(true);
                lb.setGravity(Gravity.CENTER);lb.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);
                lb.setPadding(0,dp(6),0,0);
                lb.setLayoutParams(new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.WRAP_CONTENT));
                tile.addView(lb);
                LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(compact?68:84),1);
                lp.setMargins(dp(4),dp(4),dp(4),dp(4));tile.setLayoutParams(lp);
                final Runnable act=(Runnable)app[2];
                tile.setOnClickListener(v->act.run());
                r.addView(tile);
            }
            grid.addView(r);
        }
        body.addView(grid);
        if(!d.textFiles.isEmpty()){
            TextView h=tv("本机文件",14,text,true);h.setPadding(0,dp(14),0,dp(4));
            body.addView(h);
            for(Map.Entry<String,String> e:d.textFiles.entrySet()){
                LinearLayout r=row();r.setMinimumHeight(dp(46));r.setPadding(dp(4),0,dp(4),0);
                ToolIconView iv=new ToolIconView(this,"text",dark,accent);
                iv.setLayoutParams(new LinearLayout.LayoutParams(dp(24),dp(24)));r.addView(iv);
                TextView nm=tv(e.getKey()+"（"+e.getValue().length()+" 字节）",13.5f,text,false);
                nm.setSingleLine(true);nm.setPadding(dp(10),0,0,0);
                nm.setLayoutParams(new LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,1));
                r.addView(nm);
                r.setOnClickListener(v->infoDialog(e.getKey(),e.getValue()));
                body.addView(r);body.addView(divider());
            }
        }
        return scroll(body);
    }
    String defaultServerHost(Device d){
        for(Device x:project.devices)if(x.type==DevType.SERVER&&x.firstIpIface()!=null)
            return x.firstIpIface().ip;
        return "";}
    void showMail(Device d){draftScope=devScope(d);
        page="mail";pcDev=d;
        LinearLayout body=formPage(d.name+" 电子邮件");
        EditText srvE=input("邮件服务器 IP 或域名",defaultServerHost(d));
        field(body,"邮件服务器（SMTP 25 / POP3 110）",srvE);
        EditText toE=input("收件人，如 PC2@yutracer.local","");
        field(body,"收件人",toE);
        EditText subE=input("主题","");field(body,"主题",subE);
        EditText bodyE=input("正文","");multiInput(bodyE,3);
        field(body,"正文",bodyE);
        TextView out=tv("",13,text,false);out.setPadding(dp(14),dp(8),dp(16),0);
        LinearLayout btns=row();btns.setPadding(dp(14),dp(6),dp(16),0);
        Button send=btn("发送邮件",true);
        send.setOnClickListener(v->{String msg=new Engine(project).sendMail(d,
            srvE.getText().toString().trim(),toE.getText().toString().trim(),
            subE.getText().toString().trim(),bodyE.getText().toString());
            autosave();out.setText(msg);});
        Button fetch=btn("收取邮件",false);
        fetch.setOnClickListener(v->{
            ArrayList<String> mails=new Engine(project).fetchMail(d,srvE.getText().toString().trim());
            StringBuilder b=new StringBuilder();
            if(mails.isEmpty())b.append("收件箱为空。");
            for(String m:mails){String[] parts=m.split("\\|",3);
                if(parts[0].equals("ERR"))b.append(parts.length>1?parts[1]:m);
                else b.append("发件人 ").append(parts[0]).append("\n主题 ")
                    .append(parts.length>1?parts[1]:"").append("\n")
                    .append(parts.length>2?parts[2]:"").append("\n----\n");}
            out.setText(b.toString().trim());});
        addWeighted(btns,send);addWeighted(btns,fetch);body.addView(btns);body.addView(out);
    }
    void showFtp(Device d){draftScope=devScope(d);
        page="ftp";pcDev=d;
        LinearLayout body=formPage(d.name+" FTP 客户端");
        EditText srvE=input("FTP 服务器 IP 或域名",defaultServerHost(d));
        field(body,"FTP 服务器（TCP 21）",srvE);
        EditText nameE=input("文件名，如 note.txt","note.txt");
        field(body,"文件名",nameE);
        EditText contentE=input("上传内容（上传时填写）","");multiInput(contentE,2);field(body,"文件内容",contentE);
        TextView out=tv("",13,text,false);out.setTypeface(Typeface.MONOSPACE);
        out.setPadding(dp(14),dp(8),dp(16),0);
        LinearLayout btns=row();btns.setPadding(dp(14),dp(6),dp(16),0);
        Button list=btn("列目录",false);
        list.setOnClickListener(v->out.setText(new Engine(project).ftpList(d,srvE.getText().toString().trim())));
        Button up=btn("上传",true);
        up.setOnClickListener(v->{out.setText(new Engine(project).ftpPut(d,
            srvE.getText().toString().trim(),nameE.getText().toString().trim(),
            contentE.getText().toString()));autosave();});
        Button down=btn("下载",false);
        down.setOnClickListener(v->{out.setText(new Engine(project).ftpGet(d,
            srvE.getText().toString().trim(),nameE.getText().toString().trim()));autosave();});
        addWeighted(btns,list);addWeighted(btns,up);addWeighted(btns,down);
        body.addView(btns);
        LinearLayout btns2=row();btns2.setPadding(dp(14),0,dp(16),0);
        Button tUp=btn("TFTP 上传",false);
        tUp.setOnClickListener(v->{out.setText(new Engine(project).tftpTransfer(d,
            srvE.getText().toString().trim(),nameE.getText().toString().trim(),true,
            contentE.getText().toString()));autosave();});
        Button tDown=btn("TFTP 下载",false);
        tDown.setOnClickListener(v->{out.setText(new Engine(project).tftpTransfer(d,
            srvE.getText().toString().trim(),nameE.getText().toString().trim(),false,""));autosave();});
        addWeighted(btns2,tUp);addWeighted(btns2,tDown);body.addView(btns2);body.addView(out);
    }
    void showConsole(Device d){
        // PT Terminal: only works with a console cable to router/switch
        for(Link l:project.links){
            if(!"console".equals(l.cable))continue;
            int other=l.aDev==d.id?l.bDev:(l.bDev==d.id?l.aDev:-1);
            if(other<0)continue;
            Device t=project.dev(other);
            if(t!=null&&(t.type==DevType.ROUTER||t.type==DevType.SWITCH)){
                showCli(t);return;}
        }
        infoDialog("终端（Console）",
            "未检测到控制线连接。\n\n在画布底部「连接线」里选「控制线」，"
            +"把 "+d.name+" 与路由器/交换机连起来，再打开终端即可进入对方命令行。");
    }
    void showWifi(Device d){draftScope=devScope(d);
        page="wifi";pcDev=d;
        LinearLayout body=formPage(d.name+" 无线连接");
        ArrayList<Device> aps=new Engine(project).wifiScan();
        if(aps.isEmpty()){
            TextView e=tv("未扫描到无线网络。先在画布添加无线路由器或 AP。",13.5f,muted,false);
            e.setPadding(dp(14),dp(16),dp(16),0);body.addView(e);return;}
        for(Device ap:aps){
            LinearLayout c=card();LinearLayout r=row();
            ToolIconView iv=new ToolIconView(this,"wifi",dark,accent);
            iv.setLayoutParams(new LinearLayout.LayoutParams(dp(30),dp(30)));r.addView(iv);
            LinearLayout tx=col();tx.setPadding(dp(12),0,dp(8),0);
            tx.addView(tv(ap.ssid,15,text,true));
            tx.addView(tv(ap.name+" ch"+ap.wifiChannel+" "+ap.wifiSecurity+((ap.iface("LAN")!=null&&ap.iface("LAN").hasIp())?" LAN "+ap.iface("LAN").ip:"")
                +(ap.ssid.equals(d.wifiSsid)?" · 已连接":""),12,muted,false));
            tx.setLayoutParams(new LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,1));
            r.addView(tx);
            Button conn=btn(ap.ssid.equals(d.wifiSsid)?"已连接":"连接",
                !ap.ssid.equals(d.wifiSsid));
            conn.setOnClickListener(v->{String msg=new Engine(project).wifiConnect(d,ap);
                autosave();infoDialog("无线连接",msg);showWifi(d);});
            r.addView(conn);c.addView(r);body.addView(c);
        }
    }
    void showTraffic(Device d){draftScope=devScope(d);
        page="traffic";pcDev=d;
        LinearLayout body=formPage(d.name+" 流量生成器");
        EditText dstE=input("目标 IP 或域名",defaultServerHost(d));
        field(body,"目标",dstE);
        final String[] proto={"ICMP"};final int[] port={0};
        TextView protoV=tv("ICMP（Ping）  ▾",13.5f,accent,false);
        protoV.setPadding(dp(14),dp(10),dp(16),dp(10));
        protoV.setBackground(round(surface,12,border));
        LinearLayout pw=col();pw.setPadding(dp(14),dp(4),dp(16),0);pw.addView(protoV);
        body.addView(pw);
        String[] names={"ICMP（Ping）","TCP 80 HTTP","TCP 21 FTP","TCP 25 SMTP",
            "UDP 53 DNS","UDP 69 TFTP","UDP 1812 AAA"};
        String[][] vals={{"ICMP","0"},{"TCP","80"},{"TCP","21"},{"TCP","25"},
            {"UDP","53"},{"UDP","69"},{"UDP","1812"}};
        protoV.setOnClickListener(v->{
            Runnable[] acts=new Runnable[names.length];
            for(int i=0;i<names.length;i++){final int idx=i;
                acts[i]=()->{proto[0]=vals[idx][0];port[0]=Integer.parseInt(vals[idx][1]);
                    protoV.setText(names[idx]+"  ▾");};}
            menuDialog("选择协议",names,acts);});
        EditText cntE=input("发送数量，如 5","5");field(body,"数量",cntE);
        TextView out=tv("",13,text,false);out.setTypeface(Typeface.MONOSPACE);
        out.setPadding(dp(14),dp(8),dp(16),0);
        LinearLayout btns=row();btns.setPadding(dp(14),dp(6),dp(16),0);
        Button go=btn("开始发送",true);
        go.setOnClickListener(v->{int cnt=5;
            try{cnt=Math.max(1,Math.min(50,Integer.parseInt(cntE.getText().toString().trim())));}
            catch(Exception e){}
            out.setText(new Engine(project).trafficGen(d,dstE.getText().toString().trim(),
                proto[0],port[0],cnt));});
        addWeighted(btns,go);body.addView(btns);body.addView(out);
    }
    void showAaa(Device d){draftScope=devScope(d);
        page="aaa";pcDev=d;
        LinearLayout body=formPage(d.name+" AAA 认证");
        EditText srvE=input("AAA 服务器 IP 或域名",defaultServerHost(d));
        field(body,"AAA 服务器",srvE);
        EditText userE=input("用户名","admin");field(body,"用户名",userE);
        EditText passE=input("密码","");field(body,"密码",passE);
        TextView out=tv("",13,text,false);out.setPadding(dp(14),dp(8),dp(16),0);
        LinearLayout btns=row();btns.setPadding(dp(14),dp(6),dp(16),0);
        Button go=btn("发起认证",true);
        go.setOnClickListener(v->out.setText(new Engine(project).aaaAuth(d,
            srvE.getText().toString().trim(),userE.getText().toString().trim(),
            passE.getText().toString())));
        addWeighted(btns,go);body.addView(btns);body.addView(out);
    }
    void showTextEditor(Device d){draftScope=devScope(d);
        page="textedit";pcDev=d;
        LinearLayout body=formPage(d.name+" 文本编辑器");
        EditText nameE=input("文件名，如 note.txt","note.txt");
        field(body,"文件名",nameE);
        EditText contentE=input("输入文本…",d.textFiles.containsKey("note.txt")
            ?d.textFiles.get("note.txt"):"");
        contentE.setSingleLine(false);contentE.setMinLines(6);
        contentE.setGravity(Gravity.TOP);
        field(body,"内容",contentE);
        LinearLayout btns=row();btns.setPadding(dp(14),dp(6),dp(16),0);
        Button save=btn("保存到本机文件",true);
        save.setOnClickListener(v->{String nm=nameE.getText().toString().trim();
            if(nm.length()==0)nm="note.txt";
            d.textFiles.put(nm,contentE.getText().toString());autosave();
            notify("已保存 "+nm+" 到 "+d.name+" 本机文件");});
        Button open=btn("打开已有文件",false);
        open.setOnClickListener(v->{
            if(d.textFiles.isEmpty()){infoDialog("文本编辑器","本机暂无文件，先保存一个。");return;}
            String[] names=d.textFiles.keySet().toArray(new String[0]);
            Runnable[] acts=new Runnable[names.length];
            for(int i=0;i<names.length;i++){final String nm=names[i];
                acts[i]=()->{nameE.setText(nm);contentE.setText(d.textFiles.get(nm));};}
            menuDialog("打开文件",names,acts);});
        addWeighted(btns,save);addWeighted(btns,open);body.addView(btns);
    }
    View deviceAttributesBody(Device d){
        LinearLayout body=col();body.setPadding(0,dp(4),0,dp(12));
        LinearLayout c=card();
        c.addView(tv(d.name+" · "+d.model(),16,text,true));
        TextView info=tv(new Engine(project).inspectText(d),13,text,false);
        info.setTypeface(Typeface.MONOSPACE);info.setTextIsSelectable(true);
        c.addView(info);body.addView(c);
        return scroll(body);
    }
    // Bottom device tray (mobile): category tabs + model tiles are real
    // horizontal scrollers; tray collapses to give canvas room.
    // Tapping a model only SELECTS it -- tap canvas to place.
    static final String[][] TRAY_CATS={
        {"路由器"},{"交换机"},{"终端"},{"无线"},{"安全云"},{"连接线"}};
    static final Object[][] DEVICE_CATALOG={
        {"路由器",DevType.ROUTER,"1841"},{"路由器",DevType.ROUTER,"2811"},
        {"路由器",DevType.ROUTER,"1941"},{"路由器",DevType.ROUTER,"2911"},
        {"路由器",DevType.ROUTER,"ISR4321"},
        {"交换机",DevType.SWITCH,"2960-24TT"},{"交换机",DevType.SWITCH,"3560-24PS"},
        {"交换机",DevType.SWITCH,"2960"},{"交换机",DevType.SWITCH,"3650-24PS"},
        {"交换机",DevType.HUB,"Hub-PT"},
        {"终端",DevType.PC,"PC-PT"},{"终端",DevType.LAPTOP,"Laptop-PT"},
        {"终端",DevType.SERVER,"Server-PT"},
        {"无线",DevType.WIRELESS,"WRT300N"},{"无线",DevType.AP,"AccessPoint-PT"},
        {"安全云",DevType.ASA,"ASA-5505"},{"安全云",DevType.ASA,"ASA-5506-X"},
        {"安全云",DevType.CLOUD,"Cloud-PT"},
    };
    View buildTray(){
        LinearLayout tray=col();tray.setBackgroundColor(surface);
        tray.addView(divider());
        LinearLayout head=row();head.setPadding(dp(8),dp(3),dp(4),dp(3));head.setMinimumHeight(dp(40));
        LinearLayout tabs=row();tabs.setPadding(0,0,dp(6),0);
        for(String[] c:TRAY_CATS){
            boolean sel=trayCat.equals(c[0]);
            TextView tab=tv(c[0],compact?12:12.5f,sel?accent:muted,sel);
            tab.setGravity(Gravity.CENTER);tab.setSingleLine(true);
            fitLabel(tab,Math.max(42,(screenDpW()-92)/6f));
            tab.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);
            tab.setPadding(dp(2),0,dp(2),0);
            tab.setBackground(sel?round(accentSoft,UiTokens.RADIUS,accent):null);
            tab.setOnClickListener(v->{trayCat=c[0];trayExpanded=true;showCanvasKeepSel();});
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(
                0,dp(UiTokens.SEG_DP),1);
            lp.setMargins(dp(1),0,dp(1),0);tab.setLayoutParams(lp);
            tabs.addView(tab);
        }
        head.addView(tabs,new LinearLayout.LayoutParams(0,
            ViewGroup.LayoutParams.WRAP_CONTENT,1));
        View vdiv=new View(this);vdiv.setBackgroundColor(border);
        LinearLayout.LayoutParams vdlp=new LinearLayout.LayoutParams(dp(1),dp(22));
        vdlp.setMargins(dp(2),0,dp(2),0);vdiv.setLayoutParams(vdlp);head.addView(vdiv);
        TextView handle=tv(trayExpanded?"收起 ▾":"展开 ▴",compact?12:12.5f,accent,true);
        handle.setGravity(Gravity.CENTER);handle.setSingleLine(true);
        handle.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);
        handle.setPadding(dp(8),0,dp(8),0);handle.setMinimumHeight(dp(40));handle.setMinWidth(dp(44));
        handle.setOnClickListener(v->{trayExpanded=!trayExpanded;showCanvasKeepSel();});
        head.addView(handle);
        tray.addView(head);
        if(trayExpanded){
            LinearLayout tiles=row();tiles.setPadding(dp(8),dp(2),dp(8),dp(4));
            if(trayCat.equals("连接线")){
                String[][] cables={{"auto","自动"},{"console","控制线"},{"straight","直通线"},
                    {"cross","交叉线"},{"fiber","光纤"},{"serial","串行线"}};
                for(String[] c:cables)tiles.addView(cableTile(c[0],c[1]));
            }else{
                for(Object[] dv:DEVICE_CATALOG)
                    if(dv[0].equals(trayCat))
                        tiles.addView(deviceTile((DevType)dv[1],(String)dv[2]));
                LinearLayout more=col();more.setGravity(Gravity.CENTER_HORIZONTAL);
                more.setPadding(dp(2),dp(5),dp(2),dp(3));
                more.setMinimumHeight(dp(52));
                more.setBackground(new RippleDrawable(ColorStateList.valueOf(accentSoft),null,round(0xFFFFFFFF,10,0)));
                ToolIconView iv=new ToolIconView(this,"book",dark,accent);
                int msz=compact?28:32;
                LinearLayout.LayoutParams miv=new LinearLayout.LayoutParams(dp(msz),dp(msz));
                miv.gravity=Gravity.CENTER_HORIZONTAL;iv.setLayoutParams(miv);
                more.addView(iv);
                TextView lb=tv("全部设备",11,accent,true);wrapLabel(lb,2);
                lb.setGravity(Gravity.CENTER);lb.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);
                lb.setLayoutParams(new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.WRAP_CONTENT));
                more.addView(lb);
                more.setLayoutParams(new LinearLayout.LayoutParams(dp(64),
                    ViewGroup.LayoutParams.WRAP_CONTENT));
                more.setOnClickListener(v->{pickerCat=trayCat;showDevicePicker();});
                tiles.addView(more);
            }
            tray.addView(hScroll(tiles)); // single hint lives in hint bar only
        }
        return tray;
    }
    View deviceTile(DevType t,String label){
        boolean sel=placement.isSelected(t,label);
        LinearLayout tile=col();tile.setGravity(Gravity.CENTER_HORIZONTAL);
        tile.setPadding(dp(2),dp(5),dp(2),dp(3));
        tile.setMinimumHeight(dp(52));
        tile.setBackground(sel?round(accentSoft,12,accent)
            :new RippleDrawable(ColorStateList.valueOf(accentSoft),null,round(0xFFFFFFFF,12,0)));
        IconView icon=new IconView(this,t,dark);
        int isz=compact?30:34;
        LinearLayout.LayoutParams ilp=new LinearLayout.LayoutParams(dp(isz),dp(isz));
        ilp.gravity=Gravity.CENTER_HORIZONTAL;icon.setLayoutParams(ilp);
        tile.addView(icon);
        TextView lb=tv(label,11,sel?accent:text,sel);wrapLabel(lb,2);
        lb.setGravity(Gravity.CENTER);lb.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);
        lb.setLayoutParams(new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.WRAP_CONTENT));
        tile.addView(lb);
        float labelDp=lb.getPaint().measureText(label)
            /getResources().getDisplayMetrics().density;
        int tileW=(int)Math.max(compact?60:64,Math.min(96,labelDp+10));
        tile.setLayoutParams(new LinearLayout.LayoutParams(dp(tileW),
            ViewGroup.LayoutParams.WRAP_CONTENT));
        tile.setOnClickListener(v->selectPending(t,label));
        return tile;
    }
    View cableTile(String kind,String label){
        boolean sel=linkMode&&cableChoice.equals(kind);
        LinearLayout tile=col();tile.setGravity(Gravity.CENTER_HORIZONTAL);
        tile.setPadding(dp(2),dp(5),dp(2),dp(3));
        tile.setMinimumHeight(dp(52));
        tile.setBackground(sel?round(accentSoft,12,accent)
            :new RippleDrawable(ColorStateList.valueOf(accentSoft),null,round(0xFFFFFFFF,12,0)));
        IconView icon=new IconView(this,kind,dark);
        int isz=compact?34:38;
        LinearLayout.LayoutParams ilp=new LinearLayout.LayoutParams(dp(isz),dp(isz));
        ilp.gravity=Gravity.CENTER_HORIZONTAL;icon.setLayoutParams(ilp);
        tile.addView(icon);
        TextView lb=tv(label,11,sel?accent:text,sel);lb.setGravity(Gravity.CENTER);
        lb.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);wrapLabel(lb,2);
        lb.setLayoutParams(new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.WRAP_CONTENT));
        tile.addView(lb);
        float labelDp=lb.getPaint().measureText(label)
            /getResources().getDisplayMetrics().density;
        int tileW=(int)Math.max(compact?60:64,Math.min(96,labelDp+10));
        tile.setLayoutParams(new LinearLayout.LayoutParams(dp(tileW),
            ViewGroup.LayoutParams.WRAP_CONTENT));
        tile.setOnClickListener(v->{
            if(linkMode&&cableChoice.equals(kind)){linkMode=false;linkFirst=-1;portPicker.cancel();dismissPortPopup();}
            else{cableChoice=kind;linkMode=true;linkFirst=-1;portPicker.start(kind);placement.cancel();}
            showCanvasKeepSel();});
        return tile;
    }
    // Device library: category chips (horizontal scroll) + model grid
    // (vertical scroll). Tap a model = select it, then tap canvas to place.
    void showDevicePicker(){
        page="picker";applyTheme();
        LinearLayout root=col();root.setBackgroundColor(bg);
        root.addView(blueAppBar("全部设备",true,null));
        LinearLayout chips=row();chips.setPadding(dp(8),dp(8),dp(8),dp(4));
        for(String[] c:TRAY_CATS){
            if(c[0].equals("连接线"))continue;
            boolean sel=pickerCat.equals(c[0]);
            TextView chip=tv(c[0],13,sel?0xFFFFFFFF:text,sel);chip.setSingleLine(true);
            chip.setGravity(Gravity.CENTER);
            chip.setPadding(dp(14),dp(8),dp(16),dp(8));chip.setMinimumHeight(dp(42));
            chip.setBackground(sel?round(accentFill,UiTokens.RADIUS,0):null);
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMargins(dp(3),0,dp(3),0);chip.setLayoutParams(lp);
            chip.setOnClickListener(v->{pickerCat=c[0];showDevicePicker();});
            chips.addView(chip);
        }
        root.addView(hScroll(chips));
        TextView tip=tv("点型号选中，再回画布点击放置",12,muted,false);
        tip.setPadding(dp(14),dp(4),dp(16),dp(2));root.addView(tip);
        LinearLayout grid=col();grid.setPadding(dp(10),dp(6),dp(10),dp(16));
        LinearLayout curRow=null;int colIdx=0;
        for(Object[] dv:DEVICE_CATALOG){
            if(!dv[0].equals(pickerCat))continue;
            if(colIdx%3==0){curRow=row();grid.addView(curRow);}
            final DevType t=(DevType)dv[1];final String model=(String)dv[2];
            boolean sel=placement.isSelected(t,model);
            LinearLayout card2=col();card2.setGravity(Gravity.CENTER_HORIZONTAL);
            card2.setBackground(sel?round(accentSoft,12,0)
                :new RippleDrawable(ColorStateList.valueOf(accentSoft),null,round(0xFFFFFFFF,12,0)));
            card2.setPadding(dp(6),dp(12),dp(6),dp(10));
            IconView iv=new IconView(this,t,dark);
            int psz=compact?46:62;
            LinearLayout.LayoutParams piv=new LinearLayout.LayoutParams(dp(psz),dp(psz));
            piv.gravity=Gravity.CENTER_HORIZONTAL;iv.setLayoutParams(piv);
            card2.addView(iv);
            TextView lb=tv(model,compact?12:13,sel?accent:text,sel);lb.setSingleLine(true);
            lb.setGravity(Gravity.CENTER);lb.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);
            lb.setPadding(0,dp(5),0,0);
            lb.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.WRAP_CONTENT));
            card2.addView(lb);
            LinearLayout.LayoutParams clp=new LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,1);
            clp.setMargins(dp(5),dp(5),dp(5),dp(5));card2.setLayoutParams(clp);
            card2.setOnClickListener(v->{trayCat=pickerCat;selectPending(t,model);});
            curRow.addView(card2);colIdx++;
        }
        while(colIdx%3!=0&&curRow!=null){View sp=new View(this);
            sp.setLayoutParams(new LinearLayout.LayoutParams(0,dp(1),1));curRow.addView(sp);colIdx++;}
        root.addView(scroll(grid),new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,0,1));
        setRoot(root);
    }
    // rebuild canvas page keeping current selection (tray tab / cable switch)
    void showCanvasKeepSel(){
        int sd=canvas!=null?canvas.selDev:-1, sl=canvas!=null?canvas.selLink:-1;
        int sn=canvas!=null?canvas.selNote:-1, ss=canvas!=null?canvas.selShape:-1;
        showCanvas();
        if(canvas!=null){canvas.selDev=sd;canvas.selLink=sl;canvas.selNote=sn;
            canvas.selShape=ss;canvas.invalidate();}
        refreshSelPanel();
    }
    void deviceContextMenu(Device d){
        if(canvas!=null){canvas.selDev=d.id;canvas.invalidate();}
        refreshSelPanel();
        deviceSheet(d);
    }
    void deviceSheet(Device d){
        LinearLayout list=col();
        list.addView(sheetSec("设备"));
        list.addView(sheetGrid(
            sheetGridItem("open","打开",true,()->openDevice(d)),
            sheetGridItem("inspect","检查",true,()->infoDialog(
                "检查 · "+d.name+"（"+typeName(d.type)+"）",
                new Engine(project).inspectText(d))),
            sheetGridItem("edit","改名",true,()->inputDialog("设备改名","新名称",d.name,
                name->{if(name.length()==0)return;
                    Device exist=project.devByName(name);
                    if(exist!=null&&exist!=d){notify("名称已存在");return;}
                    d.name=name.replace(" ","_");touch();showCanvas();
                    canvas.selDev=d.id;refreshSelPanel();})),
            sheetGridItem("copy","复制",true,()->{String nm=d.name+"_copy";int i=2;
                while(project.devByName(nm)!=null)nm=d.name+"_copy"+(i++);
                Device nd=d.copy(project.nextId++,nm);project.devices.add(nd);
                touch();showCanvas();canvas.selDev=nd.id;refreshSelPanel();})));
        if(d.isEnd()||d.type==DevType.WIRELESS||d.type==DevType.AP){
            list.addView(sheetSec("功能"));
            java.util.ArrayList<View> rows=new java.util.ArrayList<View>();
            if(d.isEnd())rows.add(sheetRow("term","命令行",true,false,()->showPcTerm(d)));
            if(d.isEnd()&&d.type!=DevType.SERVER)
                rows.add(sheetRow("web","浏览器",true,false,()->showBrowser(d)));
            if(d.type==DevType.SERVER)
                rows.add(sheetRow("service","服务配置",true,false,()->showServerConfig(d)));
            if(d.type==DevType.WIRELESS||d.type==DevType.AP)
                rows.add(sheetRow("wifi","无线配置",true,false,()->showWirelessConfig(d)));
            for(int i=0;i<rows.size();i+=2)
                list.addView(sheetPair(rows.get(i),
                    i+1<rows.size()?rows.get(i+1):null));
        }
        list.addView(sheetSec("危险操作"));
        list.addView(sheetPair(
            sheetRow("delete","删除设备",true,false,()->confirmDialog("删除设备",
                "确定删除 "+d.name+" 及其连线？",()->{snapshotUndo(d.name);
                    project.removeDevice(d.id);touch();showCanvas();})),null));
        showCategorizedSheet(d.name+" · "+d.model(),typeName(d.type),list);
    }
    // PT cable flow: tap device -> port picker popup -> tap second device
    // -> its port picker -> link with exact ports. 自动选端口 skips pickers.
    void linkTap(Device d){
        if(optAutoPort){linkTapAuto(d);return;}
        if(portPicker.state==PortPicker.IDLE)portPicker.start(cableChoice);
        if(portPicker.state==PortPicker.FIRST_PORT
            ||portPicker.state==PortPicker.SECOND_PORT){
            // tapping the same device reopens its picker; other device: hint
            int cur=portPicker.state==PortPicker.FIRST_PORT
                ?portPicker.firstDev:portPicker.secondDev;
            if(d.id==cur)showPortPopup(d);
            else notify("先在弹窗里选 "+project.dev(cur).name+" 的端口");
            return;
        }
        String err=portPicker.tapDevice(project,d);
        if(err.length()>0){notify(err);refreshHint();return;}
        linkFirst=portPicker.firstDev;
        if(canvas!=null){canvas.linkFirst=linkFirst;canvas.invalidate();}
        refreshHint();showPortPopup(d);
    }
    void linkTapAuto(Device d){
        if(linkFirst<0){linkFirst=d.id;if(canvas!=null)canvas.linkFirst=d.id;
            if(canvas!=null)canvas.invalidate();refreshHint();return;}
        if(linkFirst==d.id){linkFirst=-1;if(canvas!=null){canvas.linkFirst=-1;canvas.invalidate();}return;}
        Device a=project.dev(linkFirst);linkFirst=-1;
        if(a==null)return;
        boolean aWan=a.type==DevType.WIRELESS&&(d.type==DevType.ROUTER||d.type==DevType.SERVER);
        boolean bWan=d.type==DevType.WIRELESS&&(a.type==DevType.ROUTER||a.type==DevType.SERVER);
        String ai=project.freeIface(a,aWan),bi=project.freeIface(d,bWan);
        if(ai==null||bi==null){notify("没有空闲端口了");showCanvas();return;}
        String cable=cableChoice.equals("auto")?Engine.autoCable(a,d):cableChoice;
        project.links.add(new Link(project.nextId++,a.id,ai,d.id,bi,cable));
        touch();showCanvasKeepSel();
    }
    void dismissPortPopup(){if(portPopup!=null&&portPopup.isShowing())portPopup.dismiss();
        portPopup=null;}
    void showPortPopup(final Device d){
        dismissPortPopup();
        LinearLayout box=col();box.setBackground(round(surface,UiTokens.RADIUS,border));
        box.setPadding(dp(6),dp(8),dp(6),dp(8));
        TextView title=tv(d.name+" · 选择端口（"+cableLabel(cableChoice)+"）",
            13,text,true);
        title.setPadding(dp(10),dp(2),dp(10),dp(6));title.setSingleLine(true);
        box.addView(title);
        LinearLayout list=col();
        for(PortPicker.Port port:PortPicker.ports(project,d,cableChoice)){
            final PortPicker.Port fp=port;
            boolean enabled=!port.occupied&&port.compatible;
            LinearLayout r=row();r.setMinimumHeight(dp(42));
            r.setPadding(dp(10),0,dp(10),0);
            View dot=new View(this);
            dot.setBackground(roundPill(port.occupied?0xFF64748C
                :(port.up?0xFF1E7A46:0xFF64748C),0));
            dot.setLayoutParams(new LinearLayout.LayoutParams(dp(8),dp(8)));
            r.addView(dot);
            TextView nm=tv(port.shortName,13.5f,enabled?text:muted,enabled);
            nm.setSingleLine(true);nm.setPadding(dp(8),0,dp(6),0);
            nm.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT,1));
            r.addView(nm);
            String state=port.occupied?("已被 "+port.occupiedBy+" 占用")
                :(!port.compatible?port.reason:(port.up?"空闲 · up":"空闲 · down"));
            TextView st=tv(state,11.5f,muted,false);
            st.setSingleLine(false);st.setMaxLines(2);st.setEllipsize(null);
            st.setGravity(Gravity.END);
            st.setLayoutParams(new LinearLayout.LayoutParams(dp(132),
                ViewGroup.LayoutParams.WRAP_CONTENT));
            r.addView(st);
            r.setOnClickListener(v->{
                String err=portPicker.choosePort(project,fp.name);
                if(err.length()>0){notify(err);return;} // inline reason, stay open
                dismissPortPopup();
                if(portPicker.state==PortPicker.DONE){
                    Link l=portPicker.buildLink(project);
                    portPicker.cancel();linkFirst=-1;
                    if(l!=null){project.links.add(l);touch();
                        Device a=project.dev(l.aDev),b=project.dev(l.bDev);
                        String warn="";
                        if(!"console".equals(l.cable)
                            &&!new Engine(project).cableOk(l))
                            warn="，但线缆类型不对："+new Engine(project).linkDownReason(l);
                        notify(a.name+" "+PortPicker.shortName(l.aIf)+" — "
                            +b.name+" "+PortPicker.shortName(l.bIf)+" 已连接"+warn);}
                    showCanvasKeepSel();
                }else{refreshHint();
                    if(canvas!=null)canvas.invalidate();}
            });
            list.addView(r);list.addView(divider());
        }
        final int portMaxH=(int)(getResources().getDisplayMetrics().heightPixels*0.55f);
        ScrollView svCap=new ScrollView(this){
            protected void onMeasure(int w,int h){
                super.onMeasure(w,MeasureSpec.makeMeasureSpec(
                    portMaxH,MeasureSpec.AT_MOST));}};
        svCap.addView(list);
        box.addView(svCap,new LinearLayout.LayoutParams(dp(286),
            ViewGroup.LayoutParams.WRAP_CONTENT));
        TextView cancel=tv("取消连线",12.5f,muted,false);
        cancel.setGravity(Gravity.CENTER);cancel.setMinimumHeight(dp(40));
        cancel.setPadding(0,dp(8),0,dp(8));
        cancel.setOnClickListener(v->{dismissPortPopup();portPicker.cancel();
            linkFirst=-1;if(canvas!=null){canvas.linkFirst=-1;canvas.invalidate();}
            refreshHint();});
        box.addView(cancel);
        portPopup=new PopupWindow(box,ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,true);
        portPopup.setElevation(dp(8));
        portPopup.setOnDismissListener(()->{portPopup=null;});
        if(canvas!=null){
            int[] loc=new int[2];canvas.getLocationOnScreen(loc);
            int x=loc[0]+(int)canvas.sx(d.x)+dp(28);
            int y=loc[1]+(int)canvas.sy(d.y)-dp(40);
            int maxX=getResources().getDisplayMetrics().widthPixels-dp(302);
            int maxY=getResources().getDisplayMetrics().heightPixels-dp(380);
            portPopup.showAtLocation(canvas,Gravity.NO_GRAVITY,
                Math.max(dp(8),Math.min(x,maxX)),
                Math.max(dp(60),Math.min(y,Math.max(dp(60),maxY))));
        }
    }
    // v1.7: ONE compact selected row (<=56dp). Undo lives in a floating
    // pill over the canvas, not stacked here.
    void refreshSelPanel(){
        refreshHint();
        if(selPanel==null||canvas==null)return;
        selPanel.removeAllViews();
        boolean hasSel=canvas.selDev>=0||canvas.selLink>=0||canvas.selNote>=0||canvas.selShape>=0;
        if(coordView!=null)coordView.setVisibility(hasSel?View.GONE:View.VISIBLE);
        if(!hasSel){selPanel.setPadding(0,0,0,0);return;}
        selPanel.setPadding(dp(12),dp(4),dp(8),dp(4));
        selPanel.setBackgroundColor(surface);
        Engine eng=new Engine(project);
        LinearLayout head=row();
        head.setMinimumHeight(dp(compact?48:56));
        if(canvas.selLink>=0){
            Link sel=null;for(Link l:project.links)if(l.id==canvas.selLink)sel=l;
            if(sel==null){selPanel.setPadding(0,0,0,0);return;}
            final Link fl=sel;
            Device a=project.dev(sel.aDev),b=project.dev(sel.bDev);
            IconView icon=new IconView(this,sel.cable,dark);
            icon.setLayoutParams(new LinearLayout.LayoutParams(dp(30),dp(30)));
            head.addView(icon);
            TextView info=tv(a.name+" "+Cli.shortIf(sel.aIf)+" - "+b.name+" "+Cli.shortIf(sel.bIf)
                +" · "+CanvasView.cableName(sel.cable)
                +(eng.linkUp(sel)?" · 已连通":" · 未连通"),compact?12.5f:13,text,true);
            info.setSingleLine(true);info.setEllipsize(null);
            info.setPadding(dp(8),0,dp(4),0);
            info.setLayoutParams(new LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,1));
            head.addView(info);
            head.addView(selAction("delete","删除",()->confirmDialog("删除连线",
                "确定删除这条连线？",()->{snapshotUndo("连线");project.links.remove(fl);
                canvas.selLink=-1;touch();showCanvasKeepSel();})));
            head.addView(selClose(()->{canvas.selLink=-1;canvas.invalidate();refreshSelPanel();}));
            selPanel.addView(head);return;
        }
        if(canvas.selNote>=0){
            Note n=project.note(canvas.selNote);
            if(n!=null){
                ToolIconView icon=new ToolIconView(this,"note",dark,text);
                icon.setLayoutParams(new LinearLayout.LayoutParams(dp(24),dp(24)));
                head.addView(icon);
                TextView info=tv("注释："+n.text.replace("\n"," "),compact?12.5f:13,text,true);
                info.setSingleLine(true);info.setEllipsize(null);
                info.setPadding(dp(8),0,dp(4),0);
                info.setLayoutParams(new LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,1));
                head.addView(info);
                head.addView(selAction("edit","编辑",()->editNote(n)));
                head.addView(selAction("delete","删除",()->confirmDialog("删除注释",
                    "确定删除这条注释？",()->{snapshotUndo("注释");
                    project.notes.remove(n);touch();showCanvasKeepSel();})));
                head.addView(selClose(()->{canvas.selNote=-1;canvas.invalidate();refreshSelPanel();}));
                selPanel.addView(head);return;
            }
        }
        if(canvas.selShape>=0){
            Shape sh=project.shape(canvas.selShape);
            if(sh!=null){
                ToolIconView icon=new ToolIconView(this,sh.kind,dark,text);
                icon.setLayoutParams(new LinearLayout.LayoutParams(dp(24),dp(24)));
                head.addView(icon);
                String kn=sh.kind.equals("line")?"直线标注":sh.kind.equals("rect")?"矩形标注":"椭圆标注";
                TextView info=tv(kn,compact?12.5f:13,text,true);info.setSingleLine(true);
                info.setPadding(dp(8),0,dp(4),0);
                info.setLayoutParams(new LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,1));
                head.addView(info);
                head.addView(selAction("delete","删除",()->confirmDialog("删除图形",
                    "确定删除这个图形标注？",()->{snapshotUndo("图形");
                    project.shapes.remove(sh);canvas.selShape=-1;touch();showCanvasKeepSel();})));
                head.addView(selClose(()->{canvas.selShape=-1;canvas.invalidate();refreshSelPanel();}));
                selPanel.addView(head);return;
            }
        }
        Device d=canvas.selDev>=0?project.dev(canvas.selDev):null;
        if(d==null){selPanel.setPadding(0,0,0,0);selPanel.removeAllViews();return;}
        Iface f=d.firstIpIface();
        IconView icon=new IconView(this,d.type,dark);
        int isz=compact?30:34;
        icon.setLayoutParams(new LinearLayout.LayoutParams(dp(isz),dp(isz)));
        head.addView(icon);
        TextView info=tv(d.name+" · "+d.model()+" "+typeName(d.type)
            +(f!=null?" · "+f.ip:""),compact?12.5f:13.5f,text,true);
        info.setSingleLine(true);info.setEllipsize(null);
        fitLabel(info,Math.max(90,screenDpW()-190));
        info.setPadding(dp(8),0,dp(4),0);
        info.setLayoutParams(new LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,1));
        head.addView(info);
        String openLabel=(d.type==DevType.ROUTER||d.type==DevType.SWITCH||d.type==DevType.WIRELESS)
            ?"命令行":(d.isEnd()?"桌面":"打开");
        head.addView(selAction("term",openLabel,()->openDevice(d)));
        head.addView(selAction("inspect","检查",()->infoDialog(
            "检查 · "+d.name+"（"+typeName(d.type)+"）",new Engine(project).inspectText(d))));
        head.addView(selAction("menu","更多",()->deviceActionsMenu(d)));
        head.addView(selClose(()->{canvas.selDev=-1;canvas.invalidate();refreshSelPanel();}));
        selPanel.addView(head);
    }
    // icon+label action cell in selected row, centered, >=40dp hit area
    View selAction(String iconKind,String label,Runnable act){
        LinearLayout b=col();b.setGravity(Gravity.CENTER);
        b.setMinimumWidth(dp(44));b.setMinimumHeight(dp(44));
        b.setPadding(dp(2),dp(2),dp(2),dp(2));
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(accentSoft),null,round(0xFFFFFFFF,10,0)));
        ToolIconView iv=new ToolIconView(this,iconKind,dark,accent);
        LinearLayout.LayoutParams ivlp=new LinearLayout.LayoutParams(dp(18),dp(18));
        ivlp.gravity=Gravity.CENTER_HORIZONTAL;iv.setLayoutParams(ivlp);
        b.addView(iv);
        TextView lb=tv(label,11,accent,false);lb.setSingleLine(true);
        lb.setGravity(Gravity.CENTER);lb.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);
        lb.setLayoutParams(new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.WRAP_CONTENT));
        b.addView(lb);
        b.setOnClickListener(v->act.run());
        return b;
    }
    View selClose(Runnable act){
        ToolIconView close=new ToolIconView(this,"close",dark,muted);
        close.setLayoutParams(new LinearLayout.LayoutParams(dp(40),dp(40)));
        close.setOnClickListener(v->act.run());
        return close;
    }
    void deviceActionsMenu(Device d){deviceSheet(d);}
    static String typeName(DevType t){
        switch(t){case ROUTER:return "路由器";case SWITCH:return "交换机";case PC:return "PC";
            case LAPTOP:return "笔记本";case SERVER:return "服务器";case HUB:return "集线器";
            case ASA:return "ASA防火墙";case CLOUD:return "云(WAN)";case AP:return "无线AP";
            default:return "无线路由器";}}
    void saveProject(){
        inputDialog("保存项目","项目名称",project.name,name->{
            if(name.length()>0)project.name=name;
            try{String fn=project.name.replaceAll("[\\\\/:*?\"<>|]","_")+".json";
                writeFile(new File(projectsDir(),fn),Json.projectToJson(project));
                autosave();notify("已保存到我的项目");showCanvas();}
            catch(Exception e){notify("保存失败："+e.getMessage());}});
    }
    void canvasMenu(){
        LinearLayout list=col();
        boolean hasDev=selectedDevice()!=null;
        boolean hasSel=canvas!=null&&(canvas.selDev>=0||canvas.selLink>=0
            ||canvas.selNote>=0||canvas.selShape>=0);
        list.addView(sheetSec("文件"));
        list.addView(sheetGrid(
            sheetGridItem("new","新建",true,()->newProjectDialog()),
            sheetGridItem("open","打开",true,()->showProjects()),
            sheetGridItem("save","保存",true,()->saveProjectToFile()),
            sheetGridItem("file","另存为",true,()->saveProject())));
        list.addView(sheetGrid(
            sheetGridItem("export","导出",true,()->exportProject()),
            sheetGridItem("import","导入",true,()->importProject()),
            sheetGridItem("share","分享",true,()->shareProject()),
            sheetGridItem("edit","重命名",true,()->inputDialog("重命名项目","项目名称",
                project.name,name->{if(name.length()>0){project.name=name;
                    autosave();showCanvas();}}))));
        list.addView(sheetSec("编辑"));
        list.addView(sheetPair(
            sheetRow("copy","复制选中设备",hasDev,false,()->copySelected()),
            sheetRow("delete","删除选中",hasSel,false,()->deleteSelected())));
        list.addView(sheetPair(
            sheetRow("undo","撤销删除",undoJson!=null,false,()->undoDelete()),
            sheetRow("delete","清空画布",true,false,()->confirmDialog("清空画布",
                "删除全部设备、连线和注释？",()->{
                    project.devices.clear();project.links.clear();project.notes.clear();
                    project.shapes.clear();project.pdus.clear();
                    resetCanvasState();touch();showCanvas();}))));
        list.addView(sheetSec("视图"));
        list.addView(sheetPair(
            sheetRow("fit","复位视图",true,false,()->fitCanvas()),
            sheetRow("grid",project.showGrid?"隐藏网格":"显示网格",true,false,()->{
                project.showGrid=!project.showGrid;autosave();
                if(canvas!=null){canvas.showGrid=project.showGrid;canvas.invalidate();}})));
        list.addView(sheetPair(
            sheetRow("eye","物理视图",true,false,()->showPhysical()),
            sheetRow("theme","主题",true,true,()->themeMenu())));
        list.addView(sheetPair(
            sheetRow("list",(showPduList?"隐藏":"显示")+" PDU 列表",true,false,()->{
                showPduList=!showPduList;refreshPduPanel();showCanvasKeepSel();}),
            sheetRow("list",(showEventList?"隐藏":"显示")+" 事件列表",true,false,()->{
                showEventList=!showEventList;refreshSimPanel();})));
        list.addView(sheetSec("工具"));
        list.addView(sheetPair(
            sheetRow("book","课程实验",true,false,()->showLabs()),
            sheetRow("calc","子网计算器",true,false,()->subnetCalc())));
        list.addView(sheetPair(
            sheetRow("grid","全部设备",true,false,()->showDevicePicker()),
            sheetRow("book",curLabTitle.length()>0?"实验指导":"课程实验",true,false,
                ()->{if(curLabTitle.length()>0)showActivity();else showLabs();})));
        list.addView(sheetPair(
            sheetRow("settings","设置",true,false,()->showSettings()),
            sheetRow("help","使用说明",true,false,()->showHelp())));
        list.addView(sheetPair(
            sheetRow("help","关于 YuTracer",true,false,()->infoDialog("关于 YuTracer",
                    "YuTracer v3.0.5\n为《计算机网络基础》制作的手机版网络模拟器。\n\n"
                    +"教学模拟，非思科官方产品；不兼容 .pkt，"
                    +"无线与防火墙高级模拟不在本版范围。")),
            sheetRow("back","退出 YuTracer",true,false,()->confirmExit())));
        showCategorizedSheet(project.name,
            project.devices.size()+" 台设备 · "+project.links.size()+" 条连线",list);
    }
    void themeMenu(){
        LinearLayout list=col();
        list.addView(sheetPair(
            sheetRow("theme","浅色",true,false,()->setTheme("light")),
            sheetRow("theme","深色（整体）",true,false,()->setTheme("dark"))));
        list.addView(sheetPair(
            sheetRow("theme","跟随系统",true,false,()->setTheme("system")),null));
        showCategorizedSheet("主题","当前："+themeMode,list);
    }
    void exportProject(){
        Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);
        i.setType("application/json");i.putExtra(Intent.EXTRA_TITLE,project.name+".json");
        i.addCategory(Intent.CATEGORY_OPENABLE);
        try{startActivityForResult(i,REQ_EXPORT);}catch(Exception e){notify("没有可用的文件管理器");}
    }
    void importProject(){
        Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.setType("*/*");i.addCategory(Intent.CATEGORY_OPENABLE);
        try{startActivityForResult(i,REQ_IMPORT);}catch(Exception e){notify("没有可用的文件管理器");}
    }
    void shareProject(){
        Intent i=new Intent(Intent.ACTION_SEND);i.setType("text/plain");
        i.putExtra(Intent.EXTRA_SUBJECT,project.name);
        i.putExtra(Intent.EXTRA_TEXT,Json.projectToJson(project));
        startActivity(Intent.createChooser(i,"分享项目"));
    }
    protected void onActivityResult(int req,int res,Intent data){
        super.onActivityResult(req,res,data);
        if(res!=RESULT_OK||data==null||data.getData()==null)return;
        Uri uri=data.getData();
        if(req==7411){
            aiAttach=uri.getLastPathSegment()==null?"附件":uri.getLastPathSegment();
            aiAttachUri=uri.toString();aiAttachText="";
            try{String type=getContentResolver().getType(uri);
                if(type!=null&&(type.startsWith("text/")||type.contains("json"))){
                    InputStream in=getContentResolver().openInputStream(uri);
                    ByteArrayOutputStream b=new ByteArrayOutputStream();
                    byte[] buf=new byte[8192];int n;
                    while((n=in.read(buf))>0&&b.size()<65536)b.write(buf,0,n);
                    in.close();aiAttachText=new String(b.toByteArray(),"UTF-8");}}
            catch(Exception ignore){}
            showAiChat("");return;}
        try{
            if(req==REQ_TOOL_JSON){OutputStream o=getContentResolver().openOutputStream(uri);
                o.write(pendingToolJson.getBytes("UTF-8"));o.close();pendingToolJson="";}
            else if(req==REQ_EXPORT){OutputStream o=getContentResolver().openOutputStream(uri);
                o.write(Json.projectToJson(project).getBytes("UTF-8"));o.close();notify("导出成功");}
            else if(req==REQ_IMPORT){InputStream in=getContentResolver().openInputStream(uri);
                ByteArrayOutputStream b=new ByteArrayOutputStream();byte[] buf=new byte[8192];int n;
                while((n=in.read(buf))>0)b.write(buf,0,n);in.close();
                project=Json.projectFromJson(new String(b.toByteArray(),"UTF-8"));
                curLabTitle="";projectSwitchCleanup();resetCanvasState();
                autosave();showCanvas();notify("导入成功："+project.name);}
        }catch(Exception e){notify("操作失败："+e.getMessage());}
    }

    // ---------- terminal (device CLI + PC cmd) ----------
    void showCli(Device d){dialogDev=d;devTab="命令行";showDevice(d);}
    void showPcTerm(Device d){
        page="pcterm";pcDev=d;termHist.clear();histIdx=-1;
        showTerminal(d.name+" 命令行",false);
    }
    void showTerminal(String title,boolean isCli){
        applyTheme();
        LinearLayout root=col();root.setBackgroundColor(bg);
        root.addView(blueAppBar(title,true,null));
        root.addView(buildTerminal(isCli),new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,0,1));
        setRoot(root);
    }
    // Inline interactive terminal (IOS CLI / PC cmd / console): no input box,
    // typing echoes at the prompt, blinking block cursor. See TerminalView.
    View buildTerminal(final boolean isCli){
        LinearLayout root=col();
        root.setBackgroundColor(0xFF000000);
        final TerminalView term=new TerminalView(this);term.iosMode=isCli;
        term.setTextSize(termFont);
        term.setPadding(dp(10),dp(8),dp(10),dp(10));
        final ScrollView sv=new ScrollView(this);sv.addView(term);
        sv.setFillViewport(true);
        root.addView(sv,new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,0,1));
        final TermCore core=term.core;
        core.setPrompt(isCli?cli.prompt():PcCmd.prompt());
        if(!isCli)core.append(PcCmd.banner());
        final Runnable scrollDown=()->sv.post(()->sv.fullScroll(View.FOCUS_DOWN));
        term.onChanged=scrollDown;
        term.onCtrlC=()->{pingAnim=false;animHandler.removeCallbacksAndMessages(null);};
        core.listener=new TermCore.Listener(){
            public String onComplete(String line){
                if(isCli)return cli.complete(line);
                String[] cmds={"ping ","tracert ","ipconfig","arp -a","nslookup ",
                    "netstat","route print","hostname","cls","help"};
                for(String c:cmds)if(line.length()>0&&c.startsWith(line))return c;
                return line;
            }
            public void onSubmit(String line){
                String out;
                if(isCli){out=cli.exec(line);
                    if(cli.exited){cli.exited=false;autosave();showCanvas();return;}
                    autosave();core.setPrompt(cli.prompt());}
                else out=pcExec(line);
                if(PcCmd.exited){PcCmd.exited=false;showCanvas();return;}
                if(out.equals("__CLS__")){core.clear();term.refresh();drain(core,term);return;}
                String low=line.trim().toLowerCase();
                boolean stream=(low.startsWith("ping")||low.startsWith("tracert")
                    ||low.startsWith("traceroute"))&&out.contains("\n");
                if(stream){ // line-by-line, typing ignored except Ctrl+C
                    core.running=true;pingAnim=true;
                    String[] lines=out.split("\n");
                    for(int i=0;i<lines.length;i++){final int fi=i;
                        animHandler.postDelayed(()->{
                            if(!core.running)return;
                            core.append(lines[fi]+"\n");
                            if(fi==lines.length-1){core.running=false;pingAnim=false;
                                term.refresh();drain(core,term);}
                            else term.refresh();
                        },(long)(fi*420));}
                    term.refresh();return;
                }
                if(out.length()>0)core.append(out+"\n");
                term.refresh();drain(core,term);
            }
        };
        // shortcut bar above keyboard: Tab ? ↑ ↓ ← → Ctrl+C 清屏 字号 复制 粘贴
        HorizontalScrollView keyScroll=new HorizontalScrollView(this);
        keyScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout keys=row();keys.setBackgroundColor(0xFF14181D);
        keys.setPadding(dp(6),dp(4),dp(6),dp(4));
        keyScroll.addView(keys);root.addView(keyScroll);
        String[] keyLabels={"手册","问AI","Tab","?","↑","↓","←","→","Ctrl+C","清屏","字号-","字号+","复制","粘贴"};
        for(String kl:keyLabels){
            TextView kb=tv(kl,12.5f,0xFFE8ECF1,false);kb.setGravity(Gravity.CENTER);
            kb.setSingleLine(true);kb.setPadding(dp(12),dp(8),dp(12),dp(8));
            kb.setMinimumHeight(dp(40));
            kb.setBackground(round(0xFF232B34,10,0xFF2E3844));
            LinearLayout.LayoutParams klp=new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,ViewGroup.LayoutParams.WRAP_CONTENT);
            klp.setMargins(dp(3),0,dp(3),0);kb.setLayoutParams(klp);
            kb.setOnClickListener(v->{
                if(kl.equals("手册")){showCmdManual();return;}
                if(kl.equals("问AI")){
                    String tr=core.transcript();
                    if(tr.length()>1500)tr=tr.substring(tr.length()-1500);
                    showAiChat("我在终端遇到下面的输出/报错，请用工具查看拓扑与设备配置，"
                        +"解释原因并直接帮我修复验证：\n"+tr);
                    return;}
                if(kl.equals("Tab"))core.tab();
                else if(kl.equals("?"))core.submitText("?");
                else if(kl.equals("↑"))core.historyUp();
                else if(kl.equals("↓"))core.historyDown();
                else if(kl.equals("←"))core.moveLeft();
                else if(kl.equals("→"))core.moveRight();
                else if(kl.equals("Ctrl+C")){
                    if(core.ctrlC()){pingAnim=false;
                        animHandler.removeCallbacksAndMessages(null);}}
                else if(kl.equals("清屏"))core.clear();
                else if(kl.equals("字号-")){termFont=Math.max(11,termFont-1);term.setTextSize(termFont);}
                else if(kl.equals("字号+")){termFont=Math.min(18,termFont+1);term.setTextSize(termFont);}
                else if(kl.equals("复制")){
                    ClipboardManager cm=(ClipboardManager)getSystemService(CLIPBOARD_SERVICE);
                    cm.setPrimaryClip(ClipData.newPlainText("YuTracer 终端",core.transcript()
                        +core.prompt+core.line()));
                    notify("终端内容已复制");
                }else if(kl.equals("粘贴")){
                    ClipboardManager cm=(ClipboardManager)getSystemService(CLIPBOARD_SERVICE);
                    if(cm.hasPrimaryClip()&&cm.getPrimaryClip().getItemCount()>0){
                        CharSequence t=cm.getPrimaryClip().getItemAt(0).coerceToText(this);
                        if(t!=null)core.paste(t.toString());}
                    else notify("剪贴板为空");
                }
                term.cursorOn=true;term.refresh();
                if(!term.selectMode)term.focusKeyboard();
            });
            keys.addView(kb);
        }
        term.refresh();
        term.post(()->term.focusKeyboard());
        return root;
    }
    void drain(TermCore core,TerminalView term){
        // queued paste lines run sequentially after streaming output ends
        while(!core.running&&core.hasQueued()){
            if(!core.drainQueue())break;
        }
        term.refresh();
    }
    String pcExec(String raw){return PcCmd.exec(project,pcDev,raw);}
    // ---------- PC / server / wireless config ----------
    LinearLayout formPage(String title){
        applyTheme();
        LinearLayout root=col();root.setBackgroundColor(surface);
        root.addView(blueAppBar(title,true,null));
        LinearLayout body=col();body.setBackgroundColor(surface);
        body.setPadding(0,dp(2),0,dp(12));
        root.addView(scroll(body),new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,0,1));
        setRoot(root);return body;
    }
    void field(LinearLayout body,String label,EditText e){
        LinearLayout r=row();r.setPadding(dp(14),0,dp(14),0);
        r.setMinimumHeight(dp(46));
        TextView t=tv(label,12.5f,muted,false);t.setMaxLines(3);
        t.setLayoutParams(new LinearLayout.LayoutParams(dp(108),ViewGroup.LayoutParams.WRAP_CONTENT));
        r.addView(t);
        boolean multi=!e.isSingleLine()||e.getMinLines()>1;
        if(multi){e.setSingleLine(false);e.setGravity(Gravity.TOP);
            e.setPadding(dp(12),dp(10),dp(12),dp(10));
            e.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT,1));}
        else e.setLayoutParams(new LinearLayout.LayoutParams(0,dp(40),1));
        r.addView(e);body.addView(r);
        View dv=divider();
        LinearLayout.LayoutParams dlp=new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,dp(1));
        dlp.setMargins(dp(16),0,0,0);dv.setLayoutParams(dlp);body.addView(dv);}
    void showPcConfig(Device d){draftScope=devScope(d);
        page="pcconfig";pcDev=d;
        LinearLayout body=formPage(d.name+" IP 配置");
        pcConfigInto(body,d,false);
    }
    TextView sectionHeader(String label){
        TextView t=tv(label,12,muted,true);t.setSingleLine(true);
        t.setPadding(dp(14),dp(10),dp(14),dp(4));return t;}
    View listRow(String label,Runnable act){
        LinearLayout r=row();r.setMinimumHeight(dp(46));
        r.setPadding(dp(14),0,dp(14),0);
        r.setBackground(new RippleDrawable(ColorStateList.valueOf(accentSoft),null,round(0xFFFFFFFF,8,0)));
        TextView lb=tv(label,13.5f,text,false);lb.setSingleLine(true);
        lb.setLayoutParams(new LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,1));
        r.addView(lb);
        ToolIconView chev=new ToolIconView(this,"chevron",dark,muted);
        chev.setLayoutParams(new LinearLayout.LayoutParams(dp(UiTokens.CHEVRON_DP),dp(UiTokens.CHEVRON_DP)));
        r.addView(chev);
        r.setOnClickListener(v->act.run());
        LinearLayout wrap=col();wrap.addView(r);wrap.addView(divider());
        return wrap;}
    void pcConfigInto(LinearLayout body,final Device d,final boolean inDialog){
        pcDev=d;
        Iface f=d.iface("FastEthernet0");
        body.addView(sectionHeader("地址获取方式"));
        LinearLayout segWrap=row();segWrap.setPadding(dp(14),0,dp(16),dp(4));
        LinearLayout seg=row();seg.setBackground(round(surface2,10,0));
        seg.setPadding(dp(2),dp(2),dp(2),dp(2));
        String[] modes={"静态 IP","DHCP 自动"};
        for(int i=0;i<2;i++){
            boolean sel=(i==1)==("dhcp".equals(d.pcMode));
            TextView t=tv(modes[i],12.5f,sel?text:muted,sel);
            t.setGravity(Gravity.CENTER);t.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);
            t.setSingleLine(true);
            t.setBackground(sel?round(surface,8,border):null);
            t.setLayoutParams(new LinearLayout.LayoutParams(0,dp(UiTokens.SEG_DP),1));
            final boolean dhcp=i==1;
            t.setOnClickListener(v->{d.pcMode=dhcp?"dhcp":"static";autosave();
                if(inDialog)showDevice(d);else showPcConfig(d);});
            seg.addView(t);
        }
        seg.setLayoutParams(new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,dp(38)));
        segWrap.addView(seg);body.addView(segWrap);
        if("dhcp".equals(d.pcMode)){
            LinearLayout st=row();st.setPadding(dp(14),dp(4),dp(16),dp(4));
            TextView cur=tv(f.hasIp()?("当前 "+f.ip+" / "+f.mask
                +" · 网关 "+d.gateway+" · DNS "+d.dns):"尚未获取地址",12,muted,false);
            cur.setSingleLine(true);cur.setEllipsize(null);
            cur.setLayoutParams(new LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,1));
            st.addView(cur);
            TextView get=tv("获取地址",12.5f,accent,true);
            get.setGravity(Gravity.CENTER);get.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);
            get.setMinimumWidth(dp(76));get.setMinimumHeight(dp(40));
            get.setBackground(round(accentSoft,8,0));
            get.setOnClickListener(v->{String msg=new Engine(project).dhcpRequest(d);
                autosave();notify(msg);if(inDialog)showDevice(d);else showPcConfig(d);});
            st.addView(get);body.addView(st);
        }
        body.addView(sectionHeader("IPv4 配置"));
        EditText ipE=input("如 192.168.1.2",f.ip),maskE=input("如 255.255.255.0",f.mask.length()>0?f.mask:"255.255.255.0");
        EditText gwE=input("如 192.168.1.1（可空）",d.gateway),dnsE=input("如 192.168.1.10（可空）",d.dns);
        field(body,"IP 地址",ipE);field(body,"子网掩码",maskE);
        field(body,"默认网关",gwE);field(body,"DNS 服务器",dnsE);
        LinearLayout btnWrap=row();btnWrap.setPadding(dp(14),dp(14),dp(16),dp(6));
        Button save=btn("保存",true);
        save.setOnClickListener(v->{
            String ip=ipE.getText().toString().trim(),mask=maskE.getText().toString().trim();
            if(ip.length()>0&&!Ip.valid(ip)){notify("IP 地址格式错误");return;}
            if(ip.length()>0){String he=Ip.hostError(ip,mask.length()>0?mask:"255.255.255.0");
                if(he.length()>0){notify(he);return;}}
            f.ip=ip;f.mask=mask;f.up=true;
            d.gateway=gwE.getText().toString().trim();d.dns=dnsE.getText().toString().trim();
            if(!"dhcp".equals(d.pcMode))d.pcMode="static";
            autosave();notify("已保存");if(inDialog)showDevice(d);else showCanvas();});
        save.setLayoutParams(new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,dp(42)));
        btnWrap.addView(save);body.addView(btnWrap);
        body.addView(sectionHeader("工具"));
        body.addView(listRow("命令行",()->showPcTerm(d)));
        if(d.type!=DevType.SERVER)body.addView(listRow("浏览器",()->showBrowser(d)));
    }
    void showServerConfig(Device d){draftScope=devScope(d);
        page="serverconfig";
        LinearLayout body=formPage(d.name+" 服务配置");
        EditText httpE=input("网页内容",d.httpText);multiInput(httpE,3);
        field(body,"Web 页面内容（HTTP 80）",httpE);
        StringBuilder rec=new StringBuilder();
        for(Map.Entry<String,String> e:d.dnsRecords.entrySet())
            rec.append(e.getKey()).append("=").append(e.getValue()).append("\n");
        EditText dnsE=input("每行一条：域名=IP",rec.toString().trim());multiInput(dnsE,3);
        field(body,"DNS 记录（UDP 53）",dnsE);
        LinearLayout dhcpCard=card();dhcpCard.addView(tv("DHCP 服务",15,text,true));
        LinearLayout toggles=row();
        Button dhcpOn=btn(d.dhcpServerOn?"DHCP：开":"DHCP：关",d.dhcpServerOn);
        dhcpOn.setOnClickListener(v->{d.dhcpServerOn=!d.dhcpServerOn;autosave();showServerConfig(d);});
        Button httpOn=btn(d.httpOn?"Web：开":"Web：关",d.httpOn);
        httpOn.setOnClickListener(v->{d.httpOn=!d.httpOn;autosave();showServerConfig(d);});
        Button dnsOn=btn(d.dnsOn?"DNS：开":"DNS：关",d.dnsOn);
        dnsOn.setOnClickListener(v->{d.dnsOn=!d.dnsOn;autosave();showServerConfig(d);});
        addWeighted(toggles,dhcpOn);addWeighted(toggles,httpOn);addWeighted(toggles,dnsOn);
        dhcpCard.addView(toggles);
        LinearLayout toggles2=row();
        Button mailOn=btn(d.mailOn?"邮件：开":"邮件：关",d.mailOn);
        mailOn.setOnClickListener(v->{d.mailOn=!d.mailOn;autosave();showServerConfig(d);});
        Button ftpOn=btn(d.ftpOn?"FTP：开":"FTP：关",d.ftpOn);
        ftpOn.setOnClickListener(v->{d.ftpOn=!d.ftpOn;autosave();showServerConfig(d);});
        Button tftpOn=btn(d.tftpOn?"TFTP：开":"TFTP：关",d.tftpOn);
        tftpOn.setOnClickListener(v->{d.tftpOn=!d.tftpOn;autosave();showServerConfig(d);});
        Button aaaOn=btn(d.aaaOn?"AAA：开":"AAA：关",d.aaaOn);
        aaaOn.setOnClickListener(v->{d.aaaOn=!d.aaaOn;autosave();showServerConfig(d);});
        addWeighted(toggles2,mailOn);addWeighted(toggles2,ftpOn);
        addWeighted(toggles2,tftpOn);addWeighted(toggles2,aaaOn);
        dhcpCard.addView(toggles2);body.addView(dhcpCard);
        EditText domainE=input("邮件域名，如 yutracer.local",d.mailDomain);
        field(body,"邮件域名（SMTP 25 / POP3 110）",domainE);
        EditText aaaUserE=input("AAA 用户名",d.aaaUser);
        field(body,"AAA 用户名（RADIUS 1812）",aaaUserE);
        EditText aaaPassE=input("AAA 密码",d.aaaPass);
        field(body,"AAA 密码",aaaPassE);
        LinearLayout ftpCard=card();ftpCard.addView(tv("FTP / TFTP 文件",15,text,true));
        if(d.ftpFiles.isEmpty())ftpCard.addView(tv("（目录为空）",13,muted,false));
        for(Map.Entry<String,String> e:d.ftpFiles.entrySet())
            ftpCard.addView(tv(e.getKey()+"（"+e.getValue().length()+" 字节）",13,muted,false));
        body.addView(ftpCard);
        EditText startE=input("起始 IP，如 192.168.1.100",d.dhcpStart);
        EditText endE=input("结束 IP，如 192.168.1.150",d.dhcpEnd);
        EditText gwE=input("下发网关",d.dhcpGateway),dnsSrvE=input("下发 DNS",d.dhcpDns);
        field(body,"DHCP 地址池起始",startE);field(body,"DHCP 地址池结束",endE);
        field(body,"DHCP 下发网关",gwE);field(body,"DHCP 下发 DNS",dnsSrvE);
        LinearLayout btnWrap=row();btnWrap.setPadding(dp(14),dp(6),dp(16),0);
        Button save=btn("保存服务配置",true);
        save.setOnClickListener(v->{
            d.httpText=httpE.getText().toString();
            d.dnsRecords.clear();
            for(String line:dnsE.getText().toString().split("\n")){
                String[] kv=line.trim().split("=",2);
                if(kv.length==2&&Ip.valid(kv[1].trim()))
                    d.dnsRecords.put(kv[0].trim().toLowerCase(),kv[1].trim());}
            d.dhcpStart=startE.getText().toString().trim();d.dhcpEnd=endE.getText().toString().trim();
            d.dhcpGateway=gwE.getText().toString().trim();d.dhcpDns=dnsSrvE.getText().toString().trim();
            d.dhcpMask="255.255.255.0";
            d.mailDomain=domainE.getText().toString().trim();
            d.aaaUser=aaaUserE.getText().toString().trim();
            d.aaaPass=aaaPassE.getText().toString();
            autosave();notify("已保存");showCanvas();});
        addWeighted(btnWrap,save);body.addView(btnWrap);
    }
    void showWirelessConfig(Device d){draftScope=devScope(d);
        page="wificonfig";
        LinearLayout body=formPage(d.name+" 无线配置");
        EditText ssidE=input("SSID",d.ssid);field(body,"无线网络名称（SSID）",ssidE);
        EditText chE=input("信道 1-13",""+d.wifiChannel);field(body,"信道",chE);
        EditText secE=input("加密：开放/WEP/WPA2",d.wifiSecurity);field(body,"加密方式",secE);
        EditText pwE=input("无线密码",d.wifiPassword);field(body,"无线密码",pwE);
        Iface lan=d.iface("LAN"),wan=d.iface("WAN");
        if(lan==null){ // AP: ethernet uplink only, L2 bridge
            LinearLayout c2=card();
            c2.addView(tv("AP 为二层桥接：FastEthernet0 接交换机/路由器，笔记本以 SSID 关联后与上行同网段。",13,muted,false));
            body.addView(c2);
            LinearLayout bw=row();bw.setPadding(dp(14),dp(6),dp(16),0);
            Button sv=btn("保存",true);
            sv.setOnClickListener(v->{d.ssid=ssidE.getText().toString().trim();
                try{int ch=Integer.parseInt(chE.getText().toString().trim());
                    if(ch>=1&&ch<=13)d.wifiChannel=ch;}catch(Exception e){}
                d.wifiSecurity=secE.getText().toString().trim();
                d.wifiPassword=pwE.getText().toString();
                autosave();notify("已保存");showCanvas();});
            addWeighted(bw,sv);
            Button cb=btn("命令行",false);cb.setOnClickListener(v->showCli(d));addWeighted(bw,cb);
            body.addView(bw);return;}
        EditText lanE=input("LAN IP",lan.ip);field(body,"LAN 地址（内网网关）",lanE);
        EditText wanE=input("WAN IP（接外网/上级路由）",wan.ip);field(body,"WAN 地址",wanE);
        EditText wanMaskE=input("WAN 掩码",wan.mask.length()>0?wan.mask:"255.255.255.0");
        field(body,"WAN 子网掩码",wanMaskE);
        LinearLayout card=card();
        card.addView(tv("DHCP + NAT",15,text,true));
        card.addView(tv("无线路由默认给内网设备自动分配 192.168.1.x 地址，并做 NAT 转换访问外网。笔记本/PC 连到 LAN 侧后在 IP 配置里选 DHCP 获取。",13,muted,false));
        Button dhcpB=btn(d.wifiDhcp?"DHCP：开":"DHCP：关",d.wifiDhcp);
        dhcpB.setOnClickListener(v->{d.wifiDhcp=!d.wifiDhcp;autosave();showWirelessConfig(d);});
        card.addView(dhcpB);body.addView(card);
        LinearLayout btnWrap=row();btnWrap.setPadding(dp(14),dp(6),dp(16),0);
        Button save=btn("保存",true);
        save.setOnClickListener(v->{
            d.ssid=ssidE.getText().toString().trim();
            try{int ch=Integer.parseInt(chE.getText().toString().trim());
                if(ch>=1&&ch<=13)d.wifiChannel=ch;}catch(Exception e){}
            d.wifiSecurity=secE.getText().toString().trim();
            d.wifiPassword=pwE.getText().toString();
            String lip=lanE.getText().toString().trim();
            if(Ip.valid(lip)){lan.ip=lip;lan.mask="255.255.255.0";lan.up=true;
                DhcpPool pool=d.dhcpPools.get("LAN");
                if(pool!=null){pool.net=Ip.network(lip,"255.255.255.0");pool.gateway=lip;pool.dns=lip;}}
            String wip=wanE.getText().toString().trim();
            if(wip.length()>0&&Ip.valid(wip)){wan.ip=wip;wan.mask=wanMaskE.getText().toString().trim();wan.up=true;}
            autosave();notify("已保存");showCanvas();});
        addWeighted(btnWrap,save);
        Button cliB=btn("命令行",false);cliB.setOnClickListener(v->showCli(d));addWeighted(btnWrap,cliB);
        body.addView(btnWrap);
    }
    void showBrowser(Device d){draftScope=devScope(d);
        page="browser";pcDev=d;applyTheme();
        LinearLayout root=col();root.setBackgroundColor(bg);
        root.addView(blueAppBar(d.name+" 浏览器",true,null));
        LinearLayout addrRow=row();addrRow.setPadding(dp(12),dp(8),dp(12),dp(4));
        EditText addr=input("输入域名或 IP，如 www.example.local","");
        addr.setLayoutParams(new LinearLayout.LayoutParams(0,dp(48),1));
        addrRow.addView(addr);
        Button goB=toolBtn("访问",true);addrRow.addView(goB);root.addView(addrRow);
        LinearLayout body=col();body.setPadding(0,dp(4),0,dp(20));
        root.addView(scroll(body),new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,0,1));
        setRoot(root);
        Runnable visit=()->{
            String host=addr.getText().toString().trim()
                .replace("http://","").replace("https://","");
            int slash=host.indexOf('/');if(slash>0)host=host.substring(0,slash);
            body.removeAllViews();
            if(host.length()==0){notify("请输入域名或 IP");return;}
            Engine.WebResult wr=new Engine(project).fetchWeb(d,host);
            LinearLayout steps=card();steps.addView(tv("访问过程",15,text,true));
            steps.addView(tv(wr.steps.length()>0?wr.steps:"（直接按 IP 访问）",13,muted,false));
            body.addView(steps);
            LinearLayout pageCard=card();
            if(wr.ok){pageCard.addView(tv(host,16,accent,true));
                pageCard.addView(tv(wr.text,15,text,false));}
            else{pageCard.addView(tv("无法访问此网站",16,text,true));
                pageCard.addView(tv(wr.reason,14,muted,false));}
            body.addView(pageCard);
        };
        goB.setOnClickListener(v->visit.run());
        addr.setOnEditorActionListener((v,a,e)->{visit.run();return true;});
    }

    // ---------- labs / projects / settings ----------
    String manualCat="全部",manualQuery="";
    void showCmdManual(){
        page="manual";draftScope="page:manual";applyTheme();
        LinearLayout root=col();root.setBackgroundColor(surface);
        root.addView(blueAppBar("指令手册",true,null));
        LinearLayout body=col();body.setBackgroundColor(surface);
        body.setPadding(0,dp(4),0,dp(20));
        EditText search=input("搜索指令，如 vlan / ping / 路由",manualQuery);
        LinearLayout sw=row();sw.setPadding(dp(14),dp(6),dp(16),dp(2));
        search.setLayoutParams(new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,dp(40)));
        sw.addView(search);body.addView(sw);
        HorizontalScrollView chipScroll=new HorizontalScrollView(this);
        chipScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout chips=row();chips.setPadding(dp(12),dp(4),dp(12),dp(4));
        for(String c:CmdManual.CATS){
            boolean sel=c.equals(manualCat);
            TextView chip=tv(c,12.5f,sel?onAccent:muted,sel);
            chip.setGravity(Gravity.CENTER);chip.setSingleLine(true);
            chip.setPadding(dp(14),dp(8),dp(14),dp(8));
            chip.setMinimumHeight(dp(40));
            chip.setBackground(round(sel?accentFill:accentSoft,UiTokens.RADIUS,0));
            LinearLayout.LayoutParams clp=new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,ViewGroup.LayoutParams.WRAP_CONTENT);
            clp.setMargins(dp(3),0,dp(3),0);chip.setLayoutParams(clp);
            chip.setOnClickListener(v->{manualCat=c;showCmdManual();});
            chips.addView(chip);}
        chipScroll.addView(chips);body.addView(chipScroll);
        LinearLayout listBox=col();body.addView(listBox);
        Runnable render=()->{
            listBox.removeAllViews();
            ArrayList<CmdManual.Entry> items=
                CmdManual.search(manualCat,manualQuery);
            TextView cnt=tv(items.size()+" 条指令",11.5f,muted,false);
            cnt.setPadding(dp(14),dp(6),dp(16),dp(2));listBox.addView(cnt);
            String lastCat="";
            for(CmdManual.Entry e:items){
                if(!e.cat.equals(lastCat)){lastCat=e.cat;
                    TextView h=tv(e.cat,12,accent,true);
                    h.setPadding(dp(14),dp(12),dp(16),dp(2));listBox.addView(h);}
                LinearLayout r=col();r.setPadding(dp(14),dp(9),dp(16),dp(9));
                r.setMinimumHeight(dp(48));
                r.setBackground(new RippleDrawable(
                    ColorStateList.valueOf(accentSoft),null,round(0xFFFFFFFF,8,0)));
                TextView nm=tv(e.name,14.5f,text,true);nm.setSingleLine(true);
                r.addView(nm);
                TextView sy=tv(e.syntax,12,muted,false);sy.setSingleLine(true);
                sy.setEllipsize(null);
                sy.setTypeface(Typeface.MONOSPACE);r.addView(sy);
                r.setOnClickListener(v->showCmdDetail(e));
                listBox.addView(r);listBox.addView(divider());}
            if(items.isEmpty()){
                TextView em=tv("没有匹配的指令，换个关键词试试。",13,muted,false);
                em.setPadding(dp(14),dp(16),dp(16),0);listBox.addView(em);}
        };
        render.run();
        search.addTextChangedListener(new android.text.TextWatcher(){
            public void beforeTextChanged(CharSequence c,int a,int b,int n){}
            public void onTextChanged(CharSequence c,int a,int b,int n){}
            public void afterTextChanged(android.text.Editable ed){
                manualQuery=ed.toString();render.run();}});
        root.addView(scroll(body),new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,0,1));
        setRoot(root);
    }
    void showCmdDetail(CmdManual.Entry e){
        LinearLayout list=col();
        list.addView(sheetMsg(e.desc));
        list.addView(sheetSec("语法"));
        TextView sy=tv(e.syntax,13.5f,text,false);
        sy.setTypeface(Typeface.MONOSPACE);sy.setTextIsSelectable(true);
        sy.setPadding(dp(14),dp(4),dp(16),dp(4));tapHighlight(sy);list.addView(sy);
        list.addView(sheetSec("示例"));
        TextView ex=tv(e.example,13.5f,accent,false);
        ex.setTypeface(Typeface.MONOSPACE);ex.setTextIsSelectable(true);
        ex.setPadding(dp(14),dp(4),dp(16),dp(4));tapHighlight(ex);list.addView(ex);
        list.addView(sheetSec("模式"));
        TextView md=tv(e.mode,13,text,false);
        md.setPadding(dp(14),dp(4),dp(16),dp(8));list.addView(md);
        LinearLayout btns=row();btns.setPadding(dp(12),dp(6),dp(12),dp(6));
        Button copy=btn("复制示例",true);
        copy.setOnClickListener(v->{
            ClipboardManager cm=(ClipboardManager)getSystemService(CLIPBOARD_SERVICE);
            cm.setPrimaryClip(ClipData.newPlainText("YuTracer 指令",e.example));
            notify("已复制："+e.example);});
        addWeighted(btns,copy);
        Button ask=btn("问AI",false);
        ask.setOnClickListener(v->showAiChat("请讲解指令「"+e.name+"」（语法："
            +e.syntax+"，示例："+e.example+"，模式："+e.mode
            +"），并结合我当前拓扑给出用法，必要时用工具帮我配置验证。"));
        addWeighted(btns,ask);list.addView(btns);
        showCategorizedSheet(e.name,e.cat+" · 指令手册",list);
    }
    void showLabs(){draftScope="page:"+page;
        page="labs";applyTheme();
        LinearLayout root=col();root.setBackgroundColor(bg);
        root.addView(blueAppBar("课程实验 · 计算机网络基础",true,null));
        LinearLayout body=col();body.setBackgroundColor(surface);
        body.setPadding(0,dp(6),0,dp(20));
        TextView ch=tv("课程作业实验 · 6 个作业",12,muted,true);
        ch.setPadding(dp(14),dp(12),dp(16),dp(2));body.addView(ch);
        TextView chs=tv("按老师作业拓扑预置，做完点检查结果自动验证。",12,muted,false);
        chs.setPadding(dp(14),0,dp(16),dp(4));body.addView(chs);
        for(Lab lab:Labs.courseLabs()){
            LinearLayout c=card();c.setPadding(dp(14),dp(10),dp(16),dp(10));
            LinearLayout tr=row();
            TextView tt=tv(lab.title,14,text,true);
            tt.setLayoutParams(new LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,1));
            tr.addView(tt);
            String st=labState(lab);
            TextView badge=tv(st,11.5f,st.equals("已通过检查")?success:accent,true);
            badge.setPadding(dp(8),dp(3),dp(8),dp(3));
            badge.setBackground(round(accentSoft,10,0));
            tr.addView(badge);c.addView(tr);
            c.addView(tv(lab.chapter,11.5f,accent,false));
            c.addView(tv(lab.desc,12.5f,muted,false));
            c.setOnClickListener(v->showLabDetail(lab));
            body.addView(c);
        }
        TextView gh=tv("章节示例实验",12,muted,true);
        gh.setPadding(dp(14),dp(14),dp(16),dp(2));body.addView(gh);
        String curChapter="";
        for(Lab lab:Labs.all()){
            if(!lab.chapter.equals(curChapter)){curChapter=lab.chapter;
                TextView h=tv(curChapter,12,muted,true);h.setPadding(dp(14),dp(12),dp(16),dp(2));
                body.addView(h);}
            LinearLayout c=card();c.setPadding(dp(14),dp(10),dp(16),dp(10));
            c.addView(tv(lab.title,14,text,true));
            c.addView(tv(lab.desc,12.5f,muted,false));
            c.setOnClickListener(v->showLabDetail(lab));
            body.addView(c);
        }
        root.addView(scroll(body),new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,0,1));
        setRoot(root);
    }
    Lab labByTitle(String title){
        for(Lab l:Labs.allLabs())if(l.title.equals(title))return l;
        return null;
    }
    // course-lab progress persisted: 未开始 / 进行中 / 已通过检查
    String labState(Lab lab){
        if(!lab.course)return "";
        return getSharedPreferences("yutracer",MODE_PRIVATE)
            .getString("labstate_"+lab.id,"未开始");}
    void setLabState(Lab lab,String st){
        if(!lab.course)return;
        // No sticky pass: re-checking a broken topology downgrades.
        getSharedPreferences("yutracer",MODE_PRIVATE).edit()
            .putString("labstate_"+lab.id,st).apply();}
    boolean quizDone(Lab lab,int idx){
        return getSharedPreferences("yutracer",MODE_PRIVATE)
            .getBoolean("quiz_"+lab.id+"_"+idx,false);}
    void refreshQuizPassed(Lab lab){
        if(lab.quiz.isEmpty())return;
        boolean all=true;
        for(int i=0;i<lab.quiz.size();i++)if(!quizDone(lab,i))all=false;
        if(all)Labs.quizPassedIds.add(lab.id);else Labs.quizPassedIds.remove(lab.id);}
    void openLab(Lab lab){
        project=Json.projectFromJson(Json.projectToJson(lab.project));
        curLabTitle=lab.title;projectSwitchCleanup();setLabState(lab,"进行中");
        savedScale=0; // auto-fit topology (incl. big 8-PC lab) on open
        resetCanvasState();autosave();showCanvas();
        
    }
    // Activity Instructions (PT style): Objectives + Instructions +
    // Reset Activity + Check Results with real engine verification.
    // Adding a course topic = one Lab data entry (topology+steps+verify).
    void showLabDetail(Lab lab){curLabTitle=lab.title;showActivity();}
    // v2.2 guide reading helpers: small grey section headers, checklist
    // objectives, numbered step rows, copyable command blocks,
    // collapsible long text. Body 13.5sp/1.5, generous spacing.
    TextView guideSec(String label){
        TextView t=tv(label,11.5f,muted,true);
        t.setLetterSpacing(0.08f);
        t.setPadding(0,dp(22),0,dp(8));return t;
    }
    TextView guideBody(String s,int color){
        TextView t=tv(s,13.5f,color,false);t.setLineSpacing(0,1.5f);return t;
    }
    View statusDot(boolean done,boolean known){
        TextView d=tv(done?"✓":"○",done?11:17,done?0xFFFFFFFF:muted,true);
        d.setGravity(Gravity.CENTER);
        if(done)d.setBackground(roundPill(0xFF177245,0));
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(20),dp(20));
        lp.setMargins(0,dp(2),dp(10),0);d.setLayoutParams(lp);return d;
    }
    View objectiveRow(String label,boolean done,boolean known){
        LinearLayout r=row();r.setGravity(Gravity.TOP);
        r.setPadding(0,dp(6),0,dp(6));
        r.addView(statusDot(done,known));
        TextView t=guideBody(label,done?muted:text);
        t.setLayoutParams(new LinearLayout.LayoutParams(0,
            ViewGroup.LayoutParams.WRAP_CONTENT,1));
        r.addView(t);return r;
    }
    void copyText(String s,TextView label){
        ClipboardManager cm=(ClipboardManager)getSystemService(CLIPBOARD_SERVICE);
        if(cm!=null)cm.setPrimaryClip(ClipData.newPlainText("yutracer",s));
        label.setText("已复制");label.setTextColor(success);
        animHandler.postDelayed(()->{label.setText("复制");
            label.setTextColor(accent);},1600);
    }
    View commandBlock(ArrayList<String> cmds){
        LinearLayout box=col();
        box.setBackground(round(surface2,10,border));
        box.setPadding(dp(12),dp(9),dp(8),dp(9));
        LinearLayout.LayoutParams blp=new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.setMargins(dp(30),dp(6),0,dp(2));box.setLayoutParams(blp);
        StringBuilder joined=new StringBuilder();
        for(String c:cmds){if(joined.length()>0)joined.append("\n");joined.append(c);}
        LinearLayout head=row();head.setGravity(Gravity.TOP);
        TextView code=tv(joined.toString(),12.5f,text,false);
        code.setTypeface(Typeface.MONOSPACE);code.setLineSpacing(0,1.45f);
        code.setTextIsSelectable(true);
        code.setLayoutParams(new LinearLayout.LayoutParams(0,
            ViewGroup.LayoutParams.WRAP_CONTENT,1));
        head.addView(code);
        final TextView copy=tv("复制",12,accent,true);
        copy.setPadding(dp(10),dp(2),dp(6),dp(6));
        copy.setOnClickListener(v->copyText(joined.toString(),copy));
        head.addView(copy);box.addView(head);
        box.setOnClickListener(v->copyText(joined.toString(),copy));
        return box;
    }
    View stepRow(int num,LabGuide.Step st){
        LinearLayout wrap=col();wrap.setPadding(0,dp(7),0,dp(7));
        LinearLayout r=row();r.setGravity(Gravity.TOP);
        TextView n=tv(""+num,11.5f,accent,true);n.setGravity(Gravity.CENTER);
        n.setBackground(round(accentSoft,10,0));
        LinearLayout.LayoutParams nlp=new LinearLayout.LayoutParams(dp(20),dp(20));
        nlp.setMargins(0,dp(2),dp(10),0);n.setLayoutParams(nlp);r.addView(n);
        TextView t=guideBody(st.text,text);
        t.setLayoutParams(new LinearLayout.LayoutParams(0,
            ViewGroup.LayoutParams.WRAP_CONTENT,1));
        r.addView(t);wrap.addView(r);
        if(!st.cmds.isEmpty())wrap.addView(commandBlock(st.cmds));
        return wrap;
    }
    // collapsible section, default collapsed (long text stays hidden)
    View collapsible(String title,View content){
        LinearLayout wrap=col();
        LinearLayout head=row();head.setMinimumHeight(dp(48));
        head.setBackground(new RippleDrawable(ColorStateList.valueOf(accentSoft),
            null,round(0xFFFFFFFF,10,0)));
        TextView t=tv(title,11.5f,muted,true);t.setLetterSpacing(0.08f);
        t.setLayoutParams(new LinearLayout.LayoutParams(0,
            ViewGroup.LayoutParams.WRAP_CONTENT,1));
        head.addView(t);
        final TextView chev=tv("›",13,muted,false);
        chev.setPadding(dp(8),0,dp(4),0);head.addView(chev);
        content.setVisibility(View.GONE);
        head.setOnClickListener(v->{
            boolean open=content.getVisibility()!=View.VISIBLE;
            content.setVisibility(open?View.VISIBLE:View.GONE);
            chev.setText(open?"⌄":"›");});
        wrap.addView(head);wrap.addView(content);
        return wrap;
    }
    void labDiagramFullscreen(Lab lab){
        LinearLayout box=sheetBox(lab.title+" · 拓扑图");
        final LabDiagram diagram=new LabDiagram(this,lab.project);
        diagram.dark=dark;diagram.textColor=text;diagram.mutedColor=muted;
        diagram.lineColor=dark?0xFF8A99AB:0xFF5A697D;
        diagram.segColor=dark?0xFF7FB3FF:0xFF1756C4;
        diagram.bgColor=surface;
        int h=(int)(getResources().getDisplayMetrics().heightPixels*0.58f);
        diagram.setLayoutParams(new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,h));
        box.addView(diagram);
        LinearLayout acts=row();acts.setGravity(Gravity.CENTER);
        Button zin=btn("放大",false),zout=btn("缩小",false),open=btn("打开拓扑",true);
        zin.setOnClickListener(v->{diagram.zoom=Math.min(3f,diagram.zoom*1.3f);
            diagram.invalidate();});
        zout.setOnClickListener(v->{diagram.zoom=Math.max(0.6f,diagram.zoom/1.3f);
            diagram.invalidate();});
        addWeighted(acts,zout,42);addWeighted(acts,zin,42);addWeighted(acts,open,42);
        box.addView(acts);
        AlertDialog dlg=showSheet(box);
        open.setOnClickListener(v->{dlg.dismiss();openLab(lab);});
    }
    void showActivity(){draftScope="lab:"+curLabTitle;
        Lab lab=labByTitle(curLabTitle);
        if(lab==null){showLabs();return;}
        page="activity";applyTheme();refreshQuizPassed(lab);
        LinearLayout root=col();root.setBackgroundColor(bg);
        root.addView(blueAppBar("实验指导",true,()->menuDialog("实验",
            new String[]{"打开实验拓扑","重置实验","检查结果"},
            new Runnable[]{()->openLab(lab),()->openLab(lab),()->checkLabResults(lab)})));
        LinearLayout body=col();body.setPadding(dp(18),dp(14),dp(18),dp(20));
        // compact header: chapter small, title 17, intro max 2 lines
        body.addView(tv(lab.chapter,11.5f,accent,true));
        TextView title=tv(lab.title,17,text,true);
        title.setPadding(0,dp(3),0,dp(4));body.addView(title);
        TextView intro=guideBody(lab.desc,muted);
        intro.setEllipsize(null);
        body.addView(intro);
        // topology diagram from preset data (all labs with a preset)
        if(lab.project!=null&&!lab.project.devices.isEmpty()){
            LinearLayout fig=col();
            fig.setBackground(round(surface,UiTokens.RADIUS,border));
            fig.setPadding(dp(6),dp(6),dp(6),dp(2));
            LinearLayout.LayoutParams flp=new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.WRAP_CONTENT);
            flp.setMargins(0,dp(12),0,dp(2));fig.setLayoutParams(flp);
            LabDiagram diagram=new LabDiagram(this,lab.project);
            diagram.dark=dark;diagram.textColor=text;diagram.mutedColor=muted;
        diagram.lineColor=dark?0xFF8A99AB:0xFF5A697D;
        diagram.segColor=dark?0xFF7FB3FF:0xFF1756C4;
            diagram.bgColor=surface;
            diagram.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
            diagram.setOnClickListener(v->openLab(lab));
            fig.addView(diagram);
            LinearLayout cap=row();cap.setPadding(dp(8),dp(2),dp(4),dp(6));
            TextView capT=tv("拓扑图 · 点图打开拓扑",11,muted,false);
            capT.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT,1));
            cap.addView(capT);
            TextView full=tv("全屏放大",11.5f,accent,true);
            full.setPadding(dp(10),dp(4),dp(6),dp(4));
            full.setOnClickListener(v->labDiagramFullscreen(lab));
            cap.addView(full);fig.addView(cap);
            body.addView(fig);
        }
        // objectives: live checklist from engine when this lab is open
        body.addView(guideSec("实验目标"));
        boolean onLab=Labs.isLabProject(lab,project);
        ArrayList<String> objs=Labs.objectives(lab);
        int[] states=Labs.objectiveStates(lab,project);
        for(int i=0;i<objs.size();i++){
            body.addView(objectiveRow(objs.get(i),states[i]==1,onLab));
            if(i<objs.size()-1)body.addView(divider());}
        if(!onLab){
            TextView hint=tv("打开拓扑后这里实时显示完成状态",11.5f,muted,false);
            hint.setPadding(dp(30),dp(4),0,0);body.addView(hint);}
        // steps: numbered rows, commands in copyable blocks
        body.addView(guideSec("实验步骤"));
        String curGroup=null;int num=0;
        for(LabGuide.Step st:LabGuide.parse(lab.steps)){
            if(!st.group.equals(curGroup==null?"":curGroup)){
                curGroup=st.group;num=0;
                if(curGroup.length()>0){
                    TextView gh=tv(curGroup,13,text,true);
                    gh.setPadding(0,dp(12),0,dp(2));body.addView(gh);}}
            body.addView(stepRow(++num,st));
        }
        // long text collapsed by default
        if(lab.knowledge.length()>0){
            LinearLayout kc=col();kc.setPadding(0,dp(2),0,dp(8));
            for(String para:lab.knowledge.split("\n")){
                TextView pt=guideBody(para,text);
                pt.setPadding(0,dp(4),0,dp(4));kc.addView(pt);}
            body.addView(collapsible("知识点讲解",kc));}
        if(lab.commands.length()>0){
            LinearLayout mc=col();mc.setPadding(0,dp(2),0,dp(8));
            ArrayList<String> buf=new ArrayList<String>();
            for(String ln:LabGuide.commandLines(lab.commands)){
                if(LabGuide.isCommandLine(ln))buf.add(ln);
                else{
                    if(!buf.isEmpty()){mc.addView(commandBlock(buf));
                        buf=new ArrayList<String>();}
                    TextView pt=guideBody(ln,muted);
                    pt.setPadding(0,dp(4),0,dp(4));mc.addView(pt);}}
            if(!buf.isEmpty())mc.addView(commandBlock(buf));
            body.addView(collapsible("命令清单",mc));}
        if(lab.id.equals("hw3")){
            Button calc=btn("打开子网计算器验算",false);
            calc.setOnClickListener(v->subnetCalc());body.addView(calc);}
        if(!lab.quiz.isEmpty()){
            body.addView(guideSec("知识自测"));
            for(int i=0;i<lab.quiz.size();i++)body.addView(quizCard(lab,i));}
        root.addView(scroll(body),new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,0,1));
        LinearLayout btns=row();btns.setPadding(dp(12),dp(6),dp(12),dp(10));
        btns.setBackgroundColor(surface);
        Button open=btn("打开拓扑",false);
        open.setOnClickListener(v->openLab(lab));
        Button reset=btn("重置",false);
        reset.setOnClickListener(v->confirmDialog("重置实验",
            "重置为实验初始拓扑？当前修改将丢失。",()->openLab(lab)));
        Button check=btn("检查结果",true);
        check.setOnClickListener(v->checkLabResults(lab));
        Button askAi=btn("问AI",false);
        askAi.setOnClickListener(v->showAiChat("实验「"+lab.title+"」（"+lab.chapter
            +"）目标："+AiCore.join(Labs.objectives(lab),"；")
            +"。请先用工具看当前拓扑，指导我完成，卡住时直接帮我排查修复并验证。"));
        addWeighted(btns,open,44);addWeighted(btns,reset,44);
        addWeighted(btns,askAi,44);addWeighted(btns,check,44);
        root.addView(btns);
        setRoot(root);
    }
    View quizCard(Lab lab,int idx){
        Quiz q=lab.quiz.get(idx);
        LinearLayout c=col();
        c.setPadding(0,dp(12),0,dp(12));
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0,0,0,0);c.setLayoutParams(lp);
        c.addView(divider());
        TextView qt=guideBody((idx+1)+". "+q.q,text);
        qt.setTypeface(Typeface.DEFAULT_BOLD);c.addView(qt);
        TextView fb=tv("",12.5f,muted,false);fb.setLineSpacing(0,1.5f);fb.setPadding(0,dp(8),0,0);
        if(quizDone(lab,idx))fb.setText("✓ 已答对。"+q.explain);
        if(q.isFill()){
            LinearLayout r=row();
            String prevScope=draftScope;
            draftScope="quiz:"+lab.title+":"+idx;
            EditText e=input("输入答案","");draftScope=prevScope;
            e.setSingleLine(true);
            e.setLayoutParams(new LinearLayout.LayoutParams(0,dp(42),1));
            r.addView(e);
            Button go=btn("检查",true);
            go.setOnClickListener(v->{
                if(q.checkFill(e.getText().toString())){
                    markQuiz(lab,idx);fb.setText("✓ 回答正确。"+q.explain);}
                else fb.setText("✗ 不对，再想想（提示见知识点讲解）。");});
            r.addView(go);c.addView(r);
        }else{
            for(int i=0;i<q.opts.length;i++){
                final int oi=i;
                TextView ob=tv("○  "+(char)('A'+i)+". "+q.opts[i],13,text,false);
                ob.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
                ob.setMinimumHeight(dp(42));ob.setPadding(dp(6),0,dp(6),0);
                ob.setLayoutParams(new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,dp(40)));
                ob.setOnClickListener(v->{
                    if(oi==q.answer){markQuiz(lab,idx);
                        ob.setText("●  "+(char)('A'+oi)+". "+q.opts[oi]);
                        ob.setBackgroundColor(dark?0xFF17301F:0xFFE3F4E8);
                        fb.setText("✓ 回答正确。"+q.explain);}
                    else{ob.setBackgroundColor(dark?0xFF3A1D1D:0xFFFBE7E7);
                        fb.setText("✗ 不对，再想想。");}});
                c.addView(ob);c.addView(divider());}
        }
        c.addView(fb);
        return c;
    }
    void markQuiz(Lab lab,int idx){
        getSharedPreferences("yutracer",MODE_PRIVATE).edit()
            .putBoolean("quiz_"+lab.id+"_"+idx,true).apply();
        setLabState(lab,"进行中");refreshQuizPassed(lab);}
    // v2.2: check results as bottom sheet; wrong topology first offers
    // opening this lab instead of checking the wrong project.
    void checkLabResults(Lab lab){
        refreshQuizPassed(lab);
        if(!Labs.isLabProject(lab,project)){
            LinearLayout box=sheetBox("还没打开本实验拓扑");
            box.addView(sheetMsg("当前打开的是「"+project.name+"」，不是「"
                +lab.title+"」的拓扑。直接检查会对错拓扑，结果不准。"));
            Button open=sheetPrimary("打开本实验拓扑");
            Button anyway=sheetSecondary("仍按当前拓扑检查");
            Button cancel=sheetSecondary("取消");
            box.addView(sheetBtnRow(cancel,anyway,open));
            AlertDialog dlg=showSheet(box);
            open.setOnClickListener(v->{dlg.dismiss();openLab(lab);});
            anyway.setOnClickListener(v->{dlg.dismiss();showCheckSheet(lab,false);});
            cancel.setOnClickListener(v->dlg.dismiss());
            return;
        }
        showCheckSheet(lab,true);
    }
    void showCheckSheet(Lab lab,boolean writeState){
        ArrayList<String[]> rows=Labs.checkResults(lab,project);
        int passed=0;
        for(String[] r:rows)if(r[1].equals("1"))passed++;
        boolean all=passed==rows.size();
        if(lab.course&&writeState)setLabState(lab,all?"已通过检查":"进行中");
        LinearLayout box=sheetBox("检查结果");
        TextView sub=tv(lab.title,12,muted,false);
        sub.setPadding(0,dp(2),0,0);box.addView(sub);
        // progress: count + bar
        LinearLayout prog=row();prog.setPadding(0,dp(14),0,dp(6));
        TextView cnt=tv(passed+" / "+rows.size()+" 已完成",13,
            all?success:text,true);
        cnt.setLayoutParams(new LinearLayout.LayoutParams(0,
            ViewGroup.LayoutParams.WRAP_CONTENT,1));
        prog.addView(cnt);
        if(all)prog.addView(tv("实验完成",13,success,true));
        box.addView(prog);
        LinearLayout track=row();
        track.setBackground(round(surface2,4,0));
        View fill=new View(this);
        fill.setBackground(round(all?success:accent,4,0));
        fill.setLayoutParams(new LinearLayout.LayoutParams(0,dp(8),
            Math.max(passed,0)));
        View rest=new View(this);
        rest.setLayoutParams(new LinearLayout.LayoutParams(0,dp(8),
            Math.max(rows.size()-passed,0)));
        if(passed>0)track.addView(fill);
        if(passed<rows.size())track.addView(rest);
        box.addView(track);
        // objective rows: status icon + text + reason, dividers
        LinearLayout list=col();list.setPadding(0,dp(8),0,0);
        for(int i=0;i<rows.size();i++){
            String[] r=rows.get(i);boolean ok=r[1].equals("1");
            LinearLayout rowL=row();rowL.setGravity(Gravity.TOP);
            rowL.setPadding(0,dp(10),0,dp(10));
            TextView dot=tv(ok?"✓":"✕",11,0xFFFFFFFF,true);
            dot.setGravity(Gravity.CENTER);
            dot.setBackground(round(ok?0xFF177245:0xFFB42318,11,0));
            LinearLayout.LayoutParams dlp=new LinearLayout.LayoutParams(dp(22),dp(22));
            dlp.setMargins(0,dp(1),dp(10),0);dot.setLayoutParams(dlp);
            rowL.addView(dot);
            LinearLayout tx=col();
            tx.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT,1));
            tx.addView(guideBody(r[0],text));
            TextView reason=tv(r[2],12,muted,false);
            reason.setLineSpacing(0,1.45f);reason.setPadding(0,dp(2),0,0);
            tx.addView(reason);rowL.addView(tx);
            list.addView(rowL);
            if(i<rows.size()-1)list.addView(divider());
        }
        ScrollView sv=new ScrollView(this);sv.addView(list);
        int maxH=(int)(getResources().getDisplayMetrics().heightPixels*0.55f);
        sv.setLayoutParams(new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            Math.min(dp(76)*rows.size()+dp(16),maxH)));
        box.addView(sv);
        Button primary=sheetPrimary(all?"知道了"
            :(Labs.isLabProject(lab,project)?"继续配置":"打开本实验拓扑"));
        box.addView(primary);
        AlertDialog dlg=showSheet(box);
        primary.setOnClickListener(v->{dlg.dismiss();
            if(all)return;
            if(Labs.isLabProject(lab,project))showCanvas();
            else openLab(lab);});
    }
    // Save/Open mobile page: full-width list + bottom action row
    void showProjects(){draftScope="page:"+page;
        page="projects";applyTheme();
        LinearLayout root=col();root.setBackgroundColor(bg);
        root.addView(blueAppBar("保存 / 打开项目",true,null));
        LinearLayout body=col();body.setPadding(dp(14),dp(8),dp(14),dp(16));
        body.addView(tv("当前项目："+project.name,13,muted,false));
        ArrayList<File> list=projectFiles();
        if(list.isEmpty()){
            TextView empty=tv("暂无保存的项目\n点下方「保存」把当前拓扑存到我的项目。",
                13.5f,muted,false);
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(dp(14),dp(48),dp(14),dp(28));
            body.addView(empty);
        }
        for(File f:list){
            LinearLayout r=row();r.setPadding(dp(6),dp(10),dp(2),dp(10));
            r.setMinimumHeight(dp(52));
            ToolIconView fi=new ToolIconView(this,"file",dark,accent);
            fi.setLayoutParams(new LinearLayout.LayoutParams(dp(32),dp(32)));
            r.addView(fi);
            LinearLayout tx=col();tx.setPadding(dp(10),0,dp(6),0);
            TextView nm=tv(f.getName().replace(".json",""),14.5f,text,false);
            nm.setSingleLine(true);nm.setEllipsize(null);
            tx.addView(nm);
            tx.addView(tv(relTime(f.lastModified()),11.5f,muted,false));
            tx.setLayoutParams(new LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,1));
            r.addView(tx);
            ToolIconView dots=new ToolIconView(this,"overflow",dark,muted);
            dots.setLayoutParams(new LinearLayout.LayoutParams(dp(40),dp(40)));
            dots.setOnClickListener(v->menuDialog(f.getName().replace(".json",""),
                new String[]{"打开","删除"},
                new Runnable[]{()->openProjectFile(f),
                    ()->confirmDialog("删除项目","确定删除 "+f.getName()+"？",()->{
                        f.delete();showProjects();})}));
            r.addView(dots);
            r.setOnClickListener(v->openProjectFile(f));
            body.addView(r);body.addView(divider());
        }
        root.addView(scroll(body),new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,0,1));
        LinearLayout actions=row();actions.setBackgroundColor(surface);
        actions.setPadding(dp(8),dp(8),dp(8),dp(10));
        Button save=btn("保存",true);
        save.setOnClickListener(v->{saveProjectToFile();showProjects();});
        Button saveAs=btn("另存为",false);
        saveAs.setOnClickListener(v->saveProject());
        Button open=btn("打开文件",false);
        open.setOnClickListener(v->importProject());
        Button exp=btn("导出",false);
        exp.setOnClickListener(v->exportProject());
        addWeighted(actions,save);addWeighted(actions,saveAs);
        addWeighted(actions,open);addWeighted(actions,exp);
        root.addView(actions);
        setRoot(root);
    }
    // Settings IA: home is category entries only (icon+title+one
    // line+current value); every item lives on exactly one
    // category page. Categories: appearance/workspace/aiprovider/
    // aichat/aiextmcp/aipermcat/data/about.
    void showSettings(){draftScope="page:settings";
        page="settings";settingsCat="";applyTheme();
        LinearLayout root=col();root.setBackgroundColor(bg);
        root.addView(blueAppBar("设置",true,null));
        LinearLayout body=col();body.setPadding(0,dp(4),0,dp(12));
        AiCore.Provider cp=currentProvider();
        String themeVal=themeMode.equals("dark")?"深色"
            :themeMode.equals("light")?"浅色":"跟随系统";
        String[][] cats={
            {"theme","appearance","外观与界面","主题 · 界面密度 · 字号",
                themeVal+" · "+(compact?"紧凑":"标准")},
            {"gauge","workspace","画布与模拟","标签 · 端口选择 · 撤销 · 模拟速度",
                simSpeed+"x"},
            {"cloud","aiprovider","AI 供应商与模型","供应商 · API Key · 模型选择",
                cp==null?"未配置":cp.name},
            {"spark","aichat","AI 对话","助手 · 系统提示词 · 上下文保留",
                curAssistant()==null?"未选择":curAssistant().name},
            {"layers","aiextmcp","扩展与 MCP","快捷消息 · 模式 · 世界书 · Skills · 服务器",
                "外部 "+aiExtServers.size()+" 个"},
            {"shield","aipermcat","权限与工具","工具权限 · 工具轮数 · 工具列表",
                aiPermLabel()},
            {"folder","data","数据与项目","我的项目 · 导入导出 · 使用统计",""},
            {"help","about","关于与诊断","版本 · 作者 · 官方群 · 崩溃日志","v3.0.5"}};
        LinearLayout g=card();
        for(int i=0;i<cats.length;i++){
            String[] c=cats[i];
            LinearLayout row=row();row.setMinimumHeight(dp(54));
            row.setPadding(dp(2),dp(6),dp(2),dp(6));
            row.setBackground(new RippleDrawable(
                ColorStateList.valueOf(accentSoft),null,round(0xFFFFFFFF,10,0)));
            FrameLayout tile=new FrameLayout(this);
            tile.setBackground(round(accentSoft,8,0));
            ToolIconView iv=new ToolIconView(this,c[0],dark,accent);
            FrameLayout.LayoutParams ivp=new FrameLayout.LayoutParams(dp(20),dp(20));
            ivp.gravity=Gravity.CENTER;iv.setLayoutParams(ivp);
            tile.addView(iv);
            row.addView(tile,new LinearLayout.LayoutParams(dp(28),dp(28)));
            LinearLayout tx=col();tx.setPadding(dp(10),0,0,0);
            tx.addView(tv(c[2],14,text,true));
            TextView desc=tv(c[3],12,muted,false);desc.setSingleLine(true);
            desc.setEllipsize(null);fitLabel(desc,Math.max(90,screenDpW()-190));
            tx.addView(desc);
            tx.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT,1));
            row.addView(tx);
            if(c[4].length()>0){
                TextView val=tv(c[4],12,muted,false);val.setSingleLine(true);
                val.setEllipsize(null);fitLabel(val,90);
                row.addView(val);}
            ToolIconView chv=new ToolIconView(this,"chevron",dark,muted);
            chv.setLayoutParams(new LinearLayout.LayoutParams(dp(UiTokens.CHEVRON_DP),dp(UiTokens.CHEVRON_DP)));
            row.addView(chv);
            final String kind=c[1];
            row.setOnClickListener(v->showSettingsCat(kind));
            g.addView(row);
            if(i<cats.length-1){View dv=divider();
                LinearLayout.LayoutParams dlp=new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,dp(1));
                dlp.setMargins(dp(38),0,0,0);dv.setLayoutParams(dlp);
                g.addView(dv);}}
        body.addView(g);
        root.addView(scroll(body),new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,0,1));
        setRoot(root);
    }
    void showSettingsCat(String kind){
        if(kind.equals("appearance")||kind.equals("workspace")
                ||kind.equals("about")){showSettingsSub(kind);return;}
        draftScope="page:settingscat:"+kind;
        page="settingscat";settingsCat=kind;applyTheme();
        LinearLayout root=col();root.setBackgroundColor(bg);
        String title=kind.equals("aiprovider")?"AI 供应商与模型"
            :kind.equals("aichat")?"AI 对话"
            :kind.equals("aiextmcp")?"扩展与 MCP"
            :kind.equals("aipermcat")?"权限与工具":"数据与项目";
        root.addView(blueAppBar(title,true,null));
        LinearLayout body=col();body.setPadding(0,dp(4),0,dp(12));
        AiCore.Provider cp=currentProvider();
        if(kind.equals("aiprovider")){
            body.addView(settingGroup("供应商与模型",new String[][]{
                {"cloud","供应商",cp==null?"未配置"
                    :cp.name+" · "+cp.model}}));
            TextView hint=tv("在供应商页添加/编辑供应商、填写 API Key 并勾选模型；已保存的供应商与模型不会因刷新丢失。",
                12,muted,false);
            hint.setLineSpacing(0,1.4f);hint.setPadding(dp(16),dp(8),dp(16),0);
            body.addView(hint);
        }else if(kind.equals("aichat")){
            body.addView(settingGroup("对话",new String[][]{
                {"spark","助手",curAssistant()==null?"未选择":curAssistant().name},
                {"text","系统提示词","角色与工作流程"},
                {"clock","上下文保留",AiExt.keepLabel(aiKeep)}}));
        }else if(kind.equals("aiextmcp")){
            body.addView(settingGroup("扩展与服务器",new String[][]{
                {"layers","扩展管理","快捷消息 · 模式注入 · 世界书 · Skills"},
                {"globe","MCP 服务器","内置 "+AiCore.ALL_TOOLS.length
                    +" 个 · 外部 "+aiExtServers.size()+" 个"}}));
        }else if(kind.equals("aipermcat")){
            body.addView(settingGroup("权限与工具",new String[][]{
                {"shield","工具权限",aiPermLabel()},
                {"refresh","工具轮数",AiCore.TOOL_ROUNDS_LABEL},
                {"list","工具列表",AiCore.ALL_TOOLS.length+" 个"}}));
        }else{ // data
            body.addView(settingGroup("项目与数据",new String[][]{
                {"folder","我的项目","打开 · 导入 · 导出"},
                {"gauge","使用统计","Token 与工具调用"}}));
        }
        root.addView(scroll(body),new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,0,1));
        setRoot(root);
    }
    LinearLayout settingGroup(String title,String[][] rows){
        LinearLayout g=card();
        g.addView(groupTitle(title));
        for(int i=0;i<rows.length;i++){
            String[] r=rows[i];
            LinearLayout row=row();row.setMinimumHeight(dp(46));
            row.setBackground(new RippleDrawable(ColorStateList.valueOf(accentSoft),
                null,round(0xFFFFFFFF,10,0)));
            FrameLayout tile=new FrameLayout(this);
            tile.setBackground(round(accentSoft,8,0));
            ToolIconView iv=new ToolIconView(this,r[0],dark,accent);
            FrameLayout.LayoutParams ivp=new FrameLayout.LayoutParams(dp(20),dp(20));
            ivp.gravity=Gravity.CENTER;iv.setLayoutParams(ivp);
            tile.addView(iv);
            row.addView(tile,new LinearLayout.LayoutParams(dp(28),dp(28)));
            TextView lb=tv(r[1],14,text,false);lb.setSingleLine(true);
            lb.setPadding(dp(10),0,0,0);
            lb.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT,1));
            row.addView(lb);
            TextView val=tv(r[2],12,muted,false);val.setSingleLine(true);
            val.setEllipsize(null);fitLabel(val,Math.max(80,screenDpW()-230));
            val.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,ViewGroup.LayoutParams.WRAP_CONTENT));
            row.addView(val);
            ToolIconView chv=new ToolIconView(this,"chevron",dark,muted);
            chv.setLayoutParams(new LinearLayout.LayoutParams(dp(UiTokens.CHEVRON_DP),dp(UiTokens.CHEVRON_DP)));
            row.addView(chv);
            final String label=r[1];
            row.setOnClickListener(v->{
                if(label.equals("外观主题"))showSettingsSub("appearance");
                else if(label.equals("工作区与模拟"))showSettingsSub("workspace");
                else if(label.equals("界面密度"))showSettingsSub("appearance");
                else if(label.equals("供应商"))showAiProviders();
                else if(label.equals("工具权限"))showAiPerm();
                else if(label.equals("工具轮数"))infoDialog("工具轮数：无限",
                    "AI 工具调用轮数不设上限，长度截断自动续写、空回复与连接中断自动重试（退避等待），直到任务完成或你点停止。\n\n只有连续多轮完全相同的工具调用会被暂停防空转，点「继续」即可接着做。");
                else if(label.equals("上下文保留"))showCompressSheet();
                else if(label.equals("工具列表"))showAiTools();
                else if(label.equals("系统提示词"))showAiSystem();
                else if(label.equals("MCP 服务器"))showAiMcp();
                else if(label.equals("助手"))showAiAssistants();
                else if(label.equals("扩展管理"))showAiExtensions("quick");
                else if(label.equals("使用统计"))showAiUsage();
                else if(label.equals("我的项目"))showProjects();
                else showSettingsSub("about");});
            g.addView(row);
            if(i<rows.length-1){View dv=divider();
                LinearLayout.LayoutParams dlp=new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,dp(1));
                dlp.setMargins(dp(38),0,0,0);dv.setLayoutParams(dlp);g.addView(dv);}
        }
        return g;
    }
    void showSettingsSub(String kind){
        page="settingscat";settingsCat=kind;applyTheme();
        LinearLayout root=col();root.setBackgroundColor(bg);
        String title=kind.equals("workspace")?"工作区与模拟"
            :kind.equals("appearance")?"外观与界面"
            :kind.equals("about")?"关于与诊断":"关于";
        root.addView(blueAppBar(title,true,null));
        LinearLayout body=col();body.setPadding(0,dp(4),0,dp(12));
        LinearLayout opts=card();
        opts.addView(tv("工作区",14,text,true));
        opts.addView(optionSwitch("显示端口标签",optPortLabels,
            v->{optPortLabels=v;saveOption("optPortLabels",v);}));
        opts.addView(optionSwitch("显示设备名标签",optNameLabels,
            v->{optNameLabels=v;saveOption("optNameLabels",v);}));
        opts.addView(optionSwitch("显示型号标签",optModelLabels,
            v->{optModelLabels=v;saveOption("optModelLabels",v);}));
        opts.addView(optionSwitch("自动选端口（连线不弹端口选择）",optAutoPort,
            v->{optAutoPort=v;saveOption("optAutoPort",v);}));
        opts.addView(optionSwitch("允许撤销删除",optUndoDelete,
            v->{optUndoDelete=v;saveOption("optUndoDelete",v);
                if(!v)undoJson=null;}));
        LinearLayout speedRow=row();speedRow.setMinimumHeight(dp(46));
        TextView sl=tv("模拟速度",13.5f,text,false);sl.setSingleLine(true);
        sl.setLayoutParams(new LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,1));
        speedRow.addView(sl);
        TextView sv=tv(simSpeed+"x  ▾",12.5f,accent,false);sv.setSingleLine(true);
        sv.setGravity(Gravity.CENTER);
        sv.setLayoutParams(new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,dp(UiTokens.SEG_DP)));
        sv.setPadding(dp(12),0,dp(12),0);
        sv.setBackground(round(surface2,8,border));
        sv.setOnClickListener(v->{
            String[] labels={"0.5x","1.0x","2.0x","4.0x"};
            Runnable[] acts=new Runnable[4];
            for(int i=0;i<4;i++){final float sp=new float[]{0.5f,1f,2f,4f}[i];
                acts[i]=()->{simSpeed=sp;
                    getSharedPreferences("yutracer",MODE_PRIVATE).edit()
                        .putFloat("simSpeed",sp).apply();
                    showSettingsSub(kind);};}
            menuDialog("模拟速度",labels,acts);});
        speedRow.addView(sv);opts.addView(speedRow);
        speedRow.setOnClickListener(v->sv.performClick());
        if(kind.equals("workspace"))body.addView(opts);
        LinearLayout dens=card();dens.addView(tv("界面密度",14,text,true));
        dens.addView(tv("紧凑：图标和文字更小，画布显示更多拓扑。",12.5f,muted,false));
        LinearLayout dmodes=row();
        String[][] dms={{"compact","紧凑"},{"standard","标准"}};
        for(String[] m:dms){boolean sel=compact==m[0].equals("compact");
            Button b=btn(m[1],sel);
            b.setOnClickListener(v->{compact=m[0].equals("compact");
                getSharedPreferences("yutracer",MODE_PRIVATE).edit()
                    .putBoolean("densityCompact",compact).apply();
                showSettingsSub(kind);});
            addWeighted(dmodes,b);}
        dens.addView(dmodes);if(kind.equals("appearance"))body.addView(dens);
        LinearLayout fontC=card();fontC.addView(tv("字号",14,text,true));
        fontC.addView(tv("整体界面字号倍率，立即生效并保存。",12.5f,muted,false));
        LinearLayout fmodes=row();
        float[] fss={0.9f,1.0f,1.1f,1.2f};
        String[] fls={"小 0.9","标准","大 1.1","特大 1.2"};
        for(int i=0;i<fss.length;i++){final float fs=fss[i];
            Button b=btn(fls[i],Math.abs(uiFontScale-fs)<0.01f);
            b.setOnClickListener(v->{uiFontScale=fs;
                getSharedPreferences("yutracer",MODE_PRIVATE).edit()
                    .putFloat("uiFontScale",fs).apply();
                showSettingsSub(kind);});
            addWeighted(fmodes,b);}
        fontC.addView(fmodes);if(kind.equals("appearance"))body.addView(fontC);
        LinearLayout theme=card();theme.addView(tv("外观主题",14,text,true));
        theme.addView(tv("深色为整体深色：画布、终端、弹窗全部变深。",12.5f,muted,false));
        LinearLayout modes=row();
        String[][] ms={{"light","浅色"},{"dark","深色"},{"system","跟随系统"}};
        for(String[] m:ms){Button b=btn(m[1],themeMode.equals(m[0]));
            b.setOnClickListener(v->{themeMode=m[0];
                getSharedPreferences("yutracer",MODE_PRIVATE).edit().putString("theme",themeMode).apply();
                showSettingsSub(kind);});
            addWeighted(modes,b);}
        theme.addView(modes);if(kind.equals("appearance"))body.addView(theme);
        LinearLayout about=card();about.addView(tv("关于 YuTracer v3.0.5",14,text,true));
        TextView aboutTx=tv("为《计算机网络基础》制作：拓扑画布、设备 CLI、路由/ACL/NAT/DHCP/DNS/Web 模拟，六章实验预置。\n教学模拟，非思科官方产品；不兼容 .pkt。",12.5f,muted,false);
        aboutTx.setLineSpacing(0,1.4f);about.addView(aboutTx);
        if(kind.equals("about")){
            body.addView(about);
            // author card (like Linux命令手册): avatar by QQ, official group
            LinearLayout author=card();
            LinearLayout arow=row();arow.setGravity(Gravity.CENTER_VERTICAL);
            ImageView avatar=new ImageView(this);
            avatar.setLayoutParams(new LinearLayout.LayoutParams(dp(44),dp(44)));
            avatar.setBackground(round(accentSoft,UiTokens.RADIUS,0));
            avatar.setClipToOutline(true);
            arow.addView(avatar);
            LinearLayout ainfo=col();ainfo.setPadding(dp(12),0,0,0);
            ainfo.addView(tv("作者 · yue",14,text,true));
            ainfo.addView(tv("QQ 3988965606",12,muted,false));
            arow.addView(ainfo);
            author.addView(arow);
            loadQqAvatar(avatar,"3988965606");
            LinearLayout grow=row();grow.setGravity(Gravity.CENTER_VERTICAL);
            grow.setMinimumHeight(dp(46));grow.setPadding(0,dp(6),0,0);
            ToolIconView gicon=new ToolIconView(this,"comment",dark,accent);
            gicon.setLayoutParams(new LinearLayout.LayoutParams(dp(22),dp(22)));
            grow.addView(gicon);
            LinearLayout ginfo=col();ginfo.setPadding(dp(10),0,0,0);
            ginfo.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT,1));
            ginfo.addView(tv("官方 QQ 群",14,text,true));
            ginfo.addView(tv("565310763 · 点击直跳 QQ 加群",12,muted,false));
            grow.addView(ginfo);grow.addView(tv("加入 ›",13,accent,true));
            grow.setOnClickListener(v->joinQqGroup("565310763"));
            author.addView(grow);
            body.addView(author);
            LinearLayout crash=card();
            crash.addView(tv("崩溃日志",14,text,true));
            String cl=getSharedPreferences("yutracer",MODE_PRIVATE)
                .getString("crashLog","");
            TextView ctx=tv(cl.length()==0?"暂无崩溃记录。":cl,11,muted,false);
            ctx.setTypeface(Typeface.MONOSPACE);ctx.setLineSpacing(0,1.4f);
            ctx.setTextIsSelectable(true);crash.addView(ctx);
            if(cl.length()>0){
                Button clr=btn("清除崩溃日志",false);
                clr.setOnClickListener(v->{
                    getSharedPreferences("yutracer",MODE_PRIVATE).edit()
                        .remove("crashLog").apply();showSettingsSub("about");});
                crash.addView(clr);}
            body.addView(crash);}
        if(kind.equals("ai")){
            body.addView(settingGroup("AI助手",new String[][]{
                {"cloud","供应商","配置与模型"},
                {"shield","工具权限",aiPermLabel()},
                {"refresh","工具轮数",AiCore.TOOL_ROUNDS_LABEL},
            {"clock","上下文保留",AiExt.keepLabel(aiKeep)},
            {"list","工具列表",AiCore.ALL_TOOLS.length+" 个"},
                {"text","系统提示词","角色与工作流程"},
                {"globe","外部 MCP",aiExtServers.size()+" 个服务器"}}));}
        root.addView(scroll(body),new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,0,1));
        setRoot(root);
    }
    void loadQqAvatar(ImageView iv,String qq){
        File cache=new File(getFilesDir(),"qq-avatar-"+qq+".png");
        if(cache.exists()&&cache.length()>0){
            try{iv.setImageBitmap(BitmapFactory.decodeFile(cache.getAbsolutePath()));
                return;}catch(Exception ignore){}}
        new Thread(()->{
            try{
                HttpURLConnection c=(HttpURLConnection)new java.net.URL(
                    "https://q1.qlogo.cn/g?b=qq&nk="+qq+"&s=100").openConnection();
                c.setConnectTimeout(6000);c.setReadTimeout(6000);
                java.io.InputStream in=c.getInputStream();
                ByteArrayOutputStream bos=new ByteArrayOutputStream();
                byte[] buf=new byte[8192];int n;
                while((n=in.read(buf))>0)bos.write(buf,0,n);
                in.close();byte[] data=bos.toByteArray();
                if(data.length>0){
                    FileOutputStream o=new FileOutputStream(cache);
                    o.write(data);o.close();
                    Bitmap bmp=BitmapFactory.decodeByteArray(data,0,data.length);
                    if(bmp!=null)runOnUiThread(()->iv.setImageBitmap(bmp));}
            }catch(Exception ignore){/* fallback: tinted placeholder */}
        }).start();}
    void joinQqGroup(String group){
        try{
            Intent it=new Intent(Intent.ACTION_VIEW,Uri.parse(
                "mqqapi://card/show_pslcard?src_type=internal&version=1&uin="
                +group+"&card_type=group&source=qrcode"));
            startActivity(it);
        }catch(Exception e){
            ClipboardManager cm=(ClipboardManager)getSystemService(CLIPBOARD_SERVICE);
            cm.setPrimaryClip(ClipData.newPlainText("QQ群号",group));
            notify("未检测到 QQ，群号 "+group+" 已复制");}}
    void saveOption(String key,boolean v){
        getSharedPreferences("yutracer",MODE_PRIVATE).edit().putBoolean(key,v).apply();
    }
    View optionSwitch(String label,boolean on,BoolCb cb){
        LinearLayout r=row();r.setMinimumHeight(dp(UiTokens.SWITCH_ROW_DP));
        r.setBackground(flatBg());
        TextView l=tv(label,14,text,false);l.setSingleLine(true);
        l.setEllipsize(null);
        l.setLayoutParams(new LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,1));
        r.addView(l);
        Switch sw=styledSwitch();sw.setMinimumHeight(dp(40));sw.setChecked(on);
        sw.setOnCheckedChangeListener((b,checked)->cb.onToggle(checked));
        r.addView(sw);
        return r;
    }
    // ================= v2.3 AI助手 (YuPy-style) =================
    void loadAiState(){
        if(aiStateLoaded)return; // in-memory cache: never re-read/re-parse disk
        aiStateLoaded=true;
        SharedPreferences pf=getSharedPreferences("yutracer",MODE_PRIVATE);
        aiProviders=AiCore.providersFromJson(pf.getString("aiProviders",""));
        aiSessions=loadAiChat(pf);
        aiPermLevel=pf.getString("aiPermLevel","ask");
        aiSystemPrompt=pf.getString("aiSystemPrompt","");
        aiAlways=new java.util.HashSet<String>(
            java.util.Arrays.asList(pf.getString("aiAlways","").split(",")));
        aiAlways.remove("");
        aiToolOff=new java.util.HashSet<String>(
            java.util.Arrays.asList(pf.getString("aiToolOff","").split(",")));
        aiToolOff.remove("");
        aiExtServers.clear();
        for(String row:pf.getString("aiExtServers","").split("\n")){
            String[] p=row.split("\t",3);
            if(p.length>=2)aiExtServers.add(new String[]{p[0],p[1],p.length>2?p[2]:""});
        }
        aiExts=AiExt.extsFromJson(pf.getString("aiExts",""));
        if(aiExts.isEmpty())aiExts=AiExt.defaultExts();
        boolean extsMerged=!aiExts.isEmpty()&&AiExt.mergePresets(aiExts);
        aiAssistants=AiExt.assistantsFromJson(pf.getString("aiAssistants",""));
        if(aiAssistants.isEmpty())aiAssistants=AiExt.defaultAssistants();
        aiAssistantId=pf.getString("aiAssistantId","");
        aiThinking=pf.getString("aiThinking","medium");
        aiWeb=pf.getBoolean("aiWeb",false);aiWebProvider=pf.getString("aiWebProvider","bing");
        aiNotifyDone=pf.getBoolean("aiNotifyDone",false);aiShowTokenRow=pf.getBoolean("aiShowTokenRow",true);
        aiToolLog=new ArrayList<String>(java.util.Arrays.asList(pf.getString("aiToolLog","").split("\n")));
        aiToolLog.remove("");
 for(String t:AiExt.devToolNames()){aiToolOff.remove(t);aiAlways.remove(t);
     for(int i=aiToolLog.size()-1;i>=0;i--)if(aiToolLog.get(i).contains(t))aiToolLog.remove(i);}
        for(String kv:pf.getString("aiPermCat","").split(",")){String[] a=kv.split("=",2);if(a.length==2)aiPermCat.put(a[0],a[1]);}
        boolean keepMigrated=pf.getBoolean("aiKeepAllMigrated",false);
        aiKeep=AiExt.migrateKeep(pf.getInt("aiKeep",AiExt.KEEP_ALL),keepMigrated);
        if(!keepMigrated)pf.edit().putInt("aiKeep",aiKeep)
            .putBoolean("aiKeepAllMigrated",true).apply();
        drafts=Drafts.fromJson(pf.getString("drafts",""));
        int beforeSessions=aiSessions.size();
        aiSessionId=pf.getString("aiSessionId","main");
        ensureMainSession();
        // v2.9.7: recover unfinished/interrupted turn after exit
        boolean recovered=false;
        for(AiCore.Session ss:aiSessions)
            if(AiCore.recoverUnfinished(ss)){recovered=true;
                aiCanContinue=ss.id;}
        if(extsMerged||recovered)saveAiState();
        loadAiSnapshots();
    }
    void loadAiSnapshots(){
        try{File f=new File(getFilesDir(),"ai-snapshots.txt");
            if(f.exists())AiTools.snapshotsFromText(readFile(f));}
        catch(Exception ignore){}}
    void saveAiSnapshots(){
        try{writeFile(new File(getFilesDir(),"ai-snapshots.txt"),
            AiTools.snapshotsToText());}catch(Exception ignore){}}
    AiExt.Assistant curAssistant(){
        for(AiExt.Assistant a:aiAssistants)if(a.id.equals(aiAssistantId))return a;
        return aiAssistants.isEmpty()?null:aiAssistants.get(0);}
    void ensureMainSession(){
        // main pinned on top; other sessions kept for history
        // switch/delete. Tool rounds stay inside their session.
        AiCore.ensureMain(aiSessions);
        boolean found=false;
        for(AiCore.Session x:aiSessions)
            if(x.id.equals(aiSessionId))found=true;
        if(!found)aiSessionId="main";
    }
    AiCore.Session curSession(){
        ensureMainSession();
        return AiCore.sessionById(aiSessions,aiSessionId);
    }
    File aiChatFile(){return new File(getFilesDir(),"ai-chat.json");}
    ArrayList<AiCore.Session> loadAiChat(SharedPreferences pf){
        // chat file (atomic) first, .bak second, legacy prefs last
        for(String suffix:new String[]{"",".bak"}){
            try{File f=new File(getFilesDir(),"ai-chat.json"+suffix);
                if(f.exists()&&f.length()>2){
                    ArrayList<AiCore.Session> got=
                        AiCore.sessionsFromJson(readFile(f));
                    if(!got.isEmpty())return got;}
            }catch(Exception ignore){}}
        return AiCore.sessionsFromJson(pf.getString("aiSessions",""));}
    boolean saveAiChat(){
        if(!aiStateLoaded)return false; // never overwrite before load
        synchronized(aiSaveLock){
            boolean ok=writeFileAtomic(aiChatFile(),
                AiCore.sessionsToJson(aiSessions));
            if(ok)aiChatSavedAt=System.currentTimeMillis();
            return ok;}}
    // streaming increments: at most ~1 save/sec, still realtime
    void saveAiChatThrottled(){
        if(System.currentTimeMillis()-aiChatSavedAt>=700)saveAiChat();}
    void saveAiState(){
        boolean chatOk=saveAiChat();
        StringBuilder ext=new StringBuilder();
        for(String[] r:aiExtServers){
            if(ext.length()>0)ext.append("\n");
            ext.append(r[0]).append("\t").append(r[1]).append("\t").append(r[2]);}
        getSharedPreferences("yutracer",MODE_PRIVATE).edit()
            .putString("aiProviders",AiCore.providersToJson(aiProviders))
            .putString("aiSessions",chatOk?"":AiCore.sessionsToJson(aiSessions))
            .putString("aiSessionId",aiSessionId)
            .putString("aiPermLevel",aiPermLevel)
            .putString("aiSystemPrompt",aiSystemPrompt)
            .putString("aiAlways",AiCore.join(new ArrayList<String>(aiAlways),","))
            .putString("aiToolOff",AiCore.join(new ArrayList<String>(aiToolOff),","))
            .putString("aiExtServers",ext.toString())
            .putString("aiExts",AiExt.extsToJson(aiExts))
            .putString("aiAssistants",AiExt.assistantsToJson(aiAssistants))
            .putString("aiAssistantId",aiAssistantId).putString("aiThinking",aiThinking)
            .putBoolean("aiWeb",aiWeb).putInt("aiKeep",aiKeep)
            .putString("aiWebProvider",aiWebProvider).putBoolean("aiNotifyDone",aiNotifyDone)
            .putBoolean("aiShowTokenRow",aiShowTokenRow)
            .putString("aiToolLog",AiCore.join(aiToolLog,"\n"))
            .putString("aiPermCat",permCatString()).apply();
    }
    AiCore.Provider currentProvider(){
        String id=getSharedPreferences("yutracer",MODE_PRIVATE)
            .getString("aiProviderId","");
        for(AiCore.Provider p:aiProviders)if(p.id.equals(id))return p;
        return aiProviders.isEmpty()?null:aiProviders.get(0);
    }
    void setCurrentProvider(AiCore.Provider p){
        getSharedPreferences("yutracer",MODE_PRIVATE).edit()
            .putString("aiProviderId",p==null?"":p.id).apply();
    }
    String permCatString(){StringBuilder b=new StringBuilder();
        for(java.util.Map.Entry<String,String> e:aiPermCat.entrySet()){
            if(b.length()>0)b.append(",");b.append(e.getKey()).append("=").append(e.getValue());}
        return b.toString();}
    String effPerm(String cat){
        String v=aiPermCat.get(cat);
        return v==null||v.equals("follow")?aiPermLevel:v;}
    void logTool(String name,String args,boolean ok){
        String a=args==null?"":args.replace("\n"," ");
        if(a.length()>120)a=a.substring(0,120);
        aiToolLog.add(0,new java.text.SimpleDateFormat("MM-dd HH:mm")
            .format(new java.util.Date())+"\t"+name+"\t"
            +(ok?"成功":"失败")+"\t"+a);
        while(aiToolLog.size()>100)aiToolLog.remove(aiToolLog.size()-1);}
    String aiPermLabel(){
        if(aiPermLevel.equals("readonly"))return "只读";
        if(aiPermLevel.equals("full"))return "完全权限";
        return "询问用户";
    }
    String systemPrompt(){
        String base=aiSystemPrompt.trim().length()>0?aiSystemPrompt
            :AiCore.DEFAULT_SYSTEM_PROMPT;
        AiExt.Assistant a=curAssistant();
        if(a!=null&&a.prompt.trim().length()>0)
            base+="\n[助手·"+a.name+"] "+a.prompt;
        return base;
    }

    // ---------- AI chat page ----------
    void showAiChat(String context){draftScope="page:"+page;
        if(toolNavGuard)return;
        captureAiDraft(); // rebuild must never eat the typed draft
        page="ai";applyTheme();
        if(context!=null&&context.length()>0)aiPendingContext=context;
        LinearLayout root=col();root.setBackgroundColor(bg);
        // YuPy top bar: back | title+session | history new settings overflow
        // YuPy AiActivity top bar copy: back | assistant+model subtitle
        // | history | new | dots; menu = YuPy anchored icon popup
        AiCore.Provider cpTop=currentProvider();
        AiExt.Assistant asstTop=curAssistant();
        LinearLayout bar=row();bar.setBackgroundColor(surface);
        bar.setPadding(dp(4),dp(4),dp(4),dp(4));bar.setMinimumHeight(dp(UiTokens.TOPBAR_DP));
        ToolIconView backBtn=yuIconBtn("back");
        backBtn.setOnClickListener(v->onBackPressed());bar.addView(backBtn);
        LinearLayout titles=col();
        TextView titleV=tv(asstTop!=null&&asstTop.name.length()>0
            ?asstTop.name:"AI 助手",16,text,true);
        titleV.setSingleLine(true);
        titleV.setEllipsize(null);
        titles.addView(titleV);
        TextView subV=tv(curSession().title+" · "
            +(cpTop==null||cpTop.model.length()==0
            ?"未配置模型":cpTop.model)+" · "+aiPermLabel(),11.5f,muted,false);
        subV.setSingleLine(true);subV.setEllipsize(null);
        fitLabel(subV,Math.max(120,screenDpW()-176));
        LinearLayout.LayoutParams subP=new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.WRAP_CONTENT);
        subP.topMargin=0;titles.addView(subV,subP);
        titles.setOnClickListener(v->showSettings());
        titles.setMinimumHeight(dp(40));titles.setGravity(Gravity.CENTER_VERTICAL);
        titles.setLayoutParams(new LinearLayout.LayoutParams(0,
            dp(40),1));
        bar.addView(titles);
        ToolIconView histBtn=yuIconBtn("clock");
        histBtn.setOnClickListener(v->showAiHistoryDrawer());
        bar.addView(histBtn);
        ToolIconView newBtn=yuIconBtn("plus");
        newBtn.setOnClickListener(v->newAiSession());bar.addView(newBtn);
        ToolIconView dotsBtn=yuIconBtn("overflow");
        dotsBtn.setOnClickListener(v->{
            boolean main=curSession().pinned;
            java.util.ArrayList<String[]> mi=new java.util.ArrayList<String[]>();
            java.util.ArrayList<Runnable> ma=new java.util.ArrayList<Runnable>();
            if(!main){
                mi.add(new String[]{"edit","重命名会话",""});
                ma.add(()->inputDialog("重命名","会话名",curSession().title,n->{
                    if(n.length()>0)curSession().title=n;saveAiState();showAiChat("");}));
                mi.add(new String[]{"spark","AI 生成标题",""});
                ma.add(()->{for(AiCore.Msg mm:curSession().msgs)
                    if(mm.role.equals("user")){
                        curSession().title=AiExt.autoTitle(mm.content);break;}
                    saveAiState();showAiChat("");});
            }
            mi.add(new String[]{"spark","助手选择",""});
            ma.add(()->showAssistantMenu(v));
            mi.add(new String[]{"settings","AI 设置","供应商、模型、助手与 MCP"});
            ma.add(()->showSettings());
            mi.add(new String[]{"star","收藏消息",""});
            ma.add(()->showStarred());
            mi.add(new String[]{"layers","分支对话","从消息长按可分叉"});
            ma.add(()->showBranches());
            mi.add(new String[]{"export","导出对话","保存或分享为 Markdown"});
            ma.add(()->exportAiChat());
            mi.add(new String[]{"undo","撤销 AI 修改",""});
            ma.add(()->{if(undoJson!=null){project=Json.projectFromJson(undoJson);
                    undoJson=null;touch();showCanvas();}
                else infoDialog("撤销 AI 修改","没有可撤销的修改。");});
            mi.add(new String[]{"close","清空当前会话","","danger"});
            ma.add(()->confirmDialog("清空当前会话",
                "本会话的全部消息将被清空，不可恢复。",()->{
                    curSession().msgs.clear();saveAiState();showAiChat("");}));
            if(!main){
                mi.add(new String[]{"trash","删除会话","","danger"});
                ma.add(()->confirmDialog("删除会话",
                    "删除「"+curSession().title+"」？",()->{
                        aiSessions.remove(curSession());aiSessionId="main";
                        saveAiState();showAiChat("");}));
            }
            yuMenu(v,null,mi.toArray(new String[0][]),
                ma.toArray(new Runnable[0]));
        });
        bar.addView(dotsBtn);
        root.addView(bar);root.addView(divider());
        // YuPy not-configured banner: BLUE_SOFT r14 + info + 去设置 pill
        if(cpTop==null||cpTop.model.length()==0){
            LinearLayout banner=row();
            banner.setBackground(flatTint(accentSoft));
            banner.setPadding(dp(10),dp(6),dp(10),dp(6));
            LinearLayout.LayoutParams bp=new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.WRAP_CONTENT);
            bp.setMargins(dp(12),dp(6),dp(12),0);banner.setLayoutParams(bp);
            ToolIconView bi=new ToolIconView(this,"help",dark,
                dark?0xFFA8CCFF:0xFF1756C4);
            banner.addView(bi,new LinearLayout.LayoutParams(dp(22),dp(22)));
            banner.addView(spacerW(8));
            TextView bt=tv("还没有配置 AI 供应商，在 AI 设置里添加供应商、Key 并选择模型后即可聊天。",
                13,text,false);
            bt.setLineSpacing(0,1.3f);
            bt.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT,1));
            banner.addView(bt);banner.addView(spacerW(8));
            TextView go=tv("去设置",13,0xFFFFFFFF,true);
            go.setGravity(Gravity.CENTER);
            go.setPadding(dp(12),dp(6),dp(12),dp(6));
            go.setBackground(round(accentFill,UiTokens.RADIUS,0));
            go.setMinimumHeight(dp(40));
            go.setOnClickListener(v->showSettings());
            banner.addView(go);
            root.addView(banner);
        }
        AiCore.Provider cp=currentProvider();
        AiExt.Assistant asst=curAssistant();
        // YuPy: model/thinking/web live in input-card controls row below
        aiMsgBox=col();
        int scrWdp=(int)(getResources().getDisplayMetrics().widthPixels
            /getResources().getDisplayMetrics().density);
        int sidePad=scrWdp>680?dp((scrWdp-640)/2):dp(12);
        aiMsgBox.setPadding(sidePad,dp(6),sidePad,dp(16));
        aiScroll=scroll(aiMsgBox);
        FrameLayout msgFrame=new FrameLayout(this);
        msgFrame.addView(aiScroll,new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT));
        // YuPy back-to-bottom FAB: 44dp circle, margin16, shown when
        // scrolled away from bottom
        ToolIconView fab=new ToolIconView(this,"down",dark,text);
        fab.setContentDescription("回到底部");
        fab.setBackground(roundPill(surface,border));
        fab.setElevation(dp(6));
        fab.setVisibility(View.GONE);
        FrameLayout.LayoutParams fabP=new FrameLayout.LayoutParams(dp(44),dp(44));
        fabP.gravity=Gravity.BOTTOM|Gravity.END;
        fabP.setMargins(0,0,dp(16),dp(16));
        fab.setLayoutParams(fabP);
        fab.setOnClickListener(v->scrollAiBottom());
        msgFrame.addView(fab);
        aiScroll.setOnScrollChangeListener((v,x,y,ox,oy)->{
            int max=aiMsgBox.getHeight()-aiScroll.getHeight();
            fab.setVisibility(max-y>dp(240)?View.VISIBLE:View.GONE);
            if(y<dp(160)&&!aiLoadingEarlier&&!aiBusy){
                int total=AiCore.snapshot(curSession()).size();
                if(AiCore.renderFrom(total,aiRenderLimit)>0){
                    aiLoadingEarlier=true;
                    int oldH=aiMsgBox.getHeight();
                    aiRenderLimit+=AiCore.RENDER_WINDOW;
                    renderAiMsgs();
                    aiScroll.post(()->{
                        aiScroll.scrollTo(0,Math.max(0,
                            aiMsgBox.getHeight()-oldH+y));
                        aiLoadingEarlier=false;});}}});
        root.addView(msgFrame,new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,0,1));
        // first frame = top bar + input card skeleton; messages render
        // next frame so entering with long context never janks entry
        aiRenderLimit=AiCore.RENDER_WINDOW;
        TextView skel=tv("加载对话…",13,muted,false);
        skel.setGravity(Gravity.CENTER);skel.setPadding(0,dp(28),0,0);
        aiMsgBox.addView(skel);
        aiMsgBox.post(()->{if(page.equals("ai")){renderAiMsgs();preparseAi();}});
        aiCtxRow=null; // v2.9.6: no token/context row above input
        // v3.0.0 MewBot/YuPy compact bottom: divider + surface bar
        // pad12/6, one radius-token input surface pad8/4/8/8,
        // input 40dp growing to 104, flat controls row 40dp:
        // plus icon, model text (flex), thinking, web, expand
        // (fullscreen editor), send circle. No capsules.
        root.addView(divider());
        LinearLayout bottom=col();bottom.setBackgroundColor(surface);
        bottom.setPadding(dp(8),dp(4),dp(8),dp(4));
        LinearLayout inputCard=col();
        inputCard.setBackground(round(bg,UiTokens.RADIUS,border));
        inputCard.setPadding(dp(6),dp(2),dp(6),dp(4));
        // YuPy input card order: attachment row, quote row, input, controls
        if(aiAttach.length()>0){
            LinearLayout ar=row();
            ar.setBackground(round(accentSoft,12,0));
            ar.setPadding(dp(10),dp(7),dp(4),dp(7));
            LinearLayout.LayoutParams arP=new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
            arP.bottomMargin=dp(6);ar.setLayoutParams(arP);
            TextView at=tv("附件："+aiAttach,12,text,false);
            at.setSingleLine(true);
            at.setEllipsize(null);
            at.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT,1));
            if(aiAttachUri.length()>0)
                at.setOnClickListener(v->showImageLarge(aiAttachUri));
            ar.addView(at);
            ToolIconView ax=new ToolIconView(this,"close",dark,muted);
            ax.setContentDescription("移除附件");
            ax.setLayoutParams(new LinearLayout.LayoutParams(dp(40),dp(40)));
            ax.setOnClickListener(v->{aiAttach="";aiAttachUri="";
                aiAttachText="";showAiChat("");});
            ar.addView(ax);inputCard.addView(ar);
        }
        if(aiQuote.length()>0){
            LinearLayout qr=row();
            qr.setBackground(round(accentSoft,12,0));
            qr.setPadding(dp(10),dp(7),dp(4),dp(7));
            LinearLayout.LayoutParams qrP=new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
            qrP.bottomMargin=dp(6);qr.setLayoutParams(qrP);
            View qbar=new View(this);qbar.setBackgroundColor(accent);
            qr.addView(qbar,new LinearLayout.LayoutParams(dp(3),
                ViewGroup.LayoutParams.MATCH_PARENT));
            TextView qt2=tv("引用："+aiQuote,12,text,false);
            qt2.setMaxLines(2);
            qt2.setEllipsize(null);
            qt2.setPadding(dp(8),0,0,0);
            qt2.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT,1));
            qr.addView(qt2);
            ToolIconView qx=new ToolIconView(this,"close",dark,muted);
            qx.setContentDescription("取消引用");
            qx.setLayoutParams(new LinearLayout.LayoutParams(dp(40),dp(40)));
            qx.setOnClickListener(v->{aiQuote="";showAiChat("");});
            qr.addView(qx);inputCard.addView(qr);
        }
        final EditText et=new EditText(this);
        aiInput=et;aiInputSession=curSession().id;
        et.setHint("输入问题，可多轮追问…");
        et.setTextSize(14.5f);et.setTextColor(text);
        et.setHintTextColor(dark?0xFFA7B4C6:0xFF5F6B7A);
        et.setBackground(null);et.setSingleLine(false);
        et.setMinLines(1);et.setMaxLines(5);
        et.setMinHeight(dp(40));et.setMaxHeight(dp(88));
        et.setGravity(Gravity.TOP|Gravity.START);
        et.setPadding(dp(4),dp(4),dp(4),dp(2));
        et.setLayoutParams(new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,dp(40)));
        bindDraft(et,"ai:"+aiInputSession);
        et.addTextChangedListener(new android.text.TextWatcher(){
            public void beforeTextChanged(CharSequence a,int b,int c,int d){}
            public void onTextChanged(CharSequence a,int b,int c,int d){}
            public void afterTextChanged(android.text.Editable e){
                int lines=Math.max(1,Math.min(5,et.getLineCount()));
                int h=dp(40)+dp(15)*(lines-1);
                if(h>dp(88))h=dp(88);
                LinearLayout.LayoutParams lp2=(LinearLayout.LayoutParams)
                    et.getLayoutParams();
                if(lp2!=null&&lp2.height!=h){lp2.height=h;et.setLayoutParams(lp2);}
            }});
        inputCard.addView(et);
        if(aiInputFocused)et.post(()->et.requestFocus());
        LinearLayout controls=row();controls.setGravity(Gravity.CENTER_VERTICAL);
        ToolIconView plus=new ToolIconView(this,"plus",dark,
            dark?0xFFA8CCFF:0xFF1756C4);
        plus.setContentDescription("更多功能");
        plus.setBackground(new RippleDrawable(
            ColorStateList.valueOf(accentSoft),null,roundPill(0xFFFFFFFF,0)));
        plus.setLayoutParams(new LinearLayout.LayoutParams(dp(40),dp(40)));
        plus.setOnClickListener(v->showAiPlusPanel());
        controls.addView(plus);
        controls.addView(spacerW(2));
        // model: flat text row, flexes and wraps, never a capsule
        TextView modelChip=tv(cp==null?"未配置供应商，点此添加"
            :(cp.model.length()>0
                ?AiCore.modelDisplayName(cp,cp.model):"选择模型"),12,
            dark?0xFFA8CCFF:0xFF1756C4,true);
        // ONE line always: shrink to 11sp floor, never wrap/truncate
        modelChip.setSingleLine(true);modelChip.setEllipsize(null);
        modelChip.setGravity(Gravity.CENTER_VERTICAL);
        modelChip.setMinimumHeight(dp(40));
        modelChip.setPadding(dp(2),0,dp(2),0);
        fitLabel(modelChip,Math.max(72,
            UiTokens.aiModelAvailDp((int)screenDpW(),1f)));
        modelChip.setBackground(new RippleDrawable(
            ColorStateList.valueOf(accentSoft),null,
            round(0xFFFFFFFF,UiTokens.RADIUS,0)));
        modelChip.setLayoutParams(new LinearLayout.LayoutParams(0,dp(40),1));
        modelChip.setOnClickListener(v->aiModelPicker());
        controls.addView(modelChip);
        controls.addView(spacerW(2));
        TextView thinkChip=tv(AiExt.thinkingLabel(aiThinking),11.5f,
            dark?0xFFA8CCFF:0xFF1756C4,true);
        thinkChip.setSingleLine(true);thinkChip.setGravity(Gravity.CENTER);
        thinkChip.setMinimumHeight(dp(40));thinkChip.setPadding(dp(4),0,dp(4),0);
        thinkChip.setBackground(new RippleDrawable(
            ColorStateList.valueOf(accentSoft),null,
            round(0xFFFFFFFF,UiTokens.RADIUS,0)));
        thinkChip.setLayoutParams(new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,dp(40)));
        thinkChip.setOnClickListener(v->menuDialog("思考深度",
            new String[]{"浅（low）","中（medium）","深（high）"},
            new Runnable[]{()->{aiThinking="low";saveAiState();
                    thinkChip.setText(AiExt.thinkingLabel(aiThinking));},
                ()->{aiThinking="medium";saveAiState();
                    thinkChip.setText(AiExt.thinkingLabel(aiThinking));},
                ()->{aiThinking="high";saveAiState();
                    thinkChip.setText(AiExt.thinkingLabel(aiThinking));}},
            aiThinking.equals("low")?0:aiThinking.equals("high")?2:1));
        controls.addView(thinkChip);
        controls.addView(spacerW(2));
        TextView webChip=tv("联网",11.5f,
            aiWeb?accent:(dark?0xFFA8CCFF:0xFF1756C4),true);
        webChip.setSingleLine(true);webChip.setGravity(Gravity.CENTER);
        webChip.setMinimumHeight(dp(40));webChip.setMinWidth(dp(44));webChip.setPadding(dp(6),0,dp(6),0);
        webChip.setBackground(aiWeb?flatTint(accentSoft)
            :new RippleDrawable(ColorStateList.valueOf(accentSoft),null,
                round(0xFFFFFFFF,UiTokens.RADIUS,0)));
        webChip.setLayoutParams(new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,dp(40)));
        webChip.setOnClickListener(v->{aiWeb=!aiWeb;saveAiState();
            webChip.setTextColor(aiWeb?accent
                :(dark?0xFFA8CCFF:0xFF1756C4));
            webChip.setBackground(aiWeb?flatTint(accentSoft)
                :new RippleDrawable(ColorStateList.valueOf(accentSoft),null,
                    round(0xFFFFFFFF,UiTokens.RADIUS,0)));});
        controls.addView(webChip);
        controls.addView(spacerW(2));
        ToolIconView expand=new ToolIconView(this,"expand",dark,muted);
        expand.setContentDescription("全屏编辑");
        expand.setBackground(new RippleDrawable(
            ColorStateList.valueOf(accentSoft),null,roundPill(0xFFFFFFFF,0)));
        expand.setLayoutParams(new LinearLayout.LayoutParams(dp(40),dp(40)));
        expand.setOnClickListener(v->showAiFullscreenEditor(et));
        controls.addView(expand);
        controls.addView(spacerW(2));
        FrameLayout sendWrap=new FrameLayout(this);
        sendWrap.setBackground(roundPill(accentFill,0));
        sendWrap.setLayoutParams(new LinearLayout.LayoutParams(dp(40),dp(40)));
        ToolIconView send=new ToolIconView(this,aiBusy?"stop":"send",
            dark,0xFFFFFFFF);
        send.setContentDescription(aiBusy?"停止生成":"发送");
        {FrameLayout.LayoutParams tlp3=new FrameLayout.LayoutParams(dp(40),dp(40));tlp3.gravity=Gravity.CENTER;send.setLayoutParams(tlp3);}
        sendWrap.addView(send);
        sendWrap.setOnClickListener(v->{
            if(aiBusy){aiStop=true;
                if(aiConn!=null)try{aiConn.disconnect();}catch(Exception e){}
                return;}
            String t=et.getText().toString().trim();
            if(t.length()==0)return;
            drafts.clear("ai:"+aiInputSession);saveDrafts();
            et.setText("");sendAi(t);});
        controls.addView(sendWrap);
        inputCard.addView(controls,new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,dp(40)));
        bottom.addView(inputCard);
        root.addView(bottom);
        setRoot(root);
        if(aiPendingContext.length()>0){
            String ctx=aiPendingContext;aiPendingContext="";
            String cur=et.getText().toString();
            et.setText(cur.length()>0?cur+"\n"+ctx:ctx);
            et.setSelection(et.getText().length());
        }
        scrollAiBottom();
    }

    // Fullscreen editor for the AI input: draft + cursor sync live
    // both ways, 完成 returns focus/cursor, 发送 clears the draft.
    void showAiFullscreenEditor(final EditText et){
        captureAiDraft();
        final Dialog dlg=new Dialog(this,
            android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        LinearLayout root=col();root.setBackgroundColor(bg);
        LinearLayout bar=row();bar.setBackgroundColor(surface);
        bar.setPadding(dp(8),dp(4),dp(8),dp(4));
        bar.setMinimumHeight(dp(48));
        TextView cancel=tv("取消",14,muted,false);
        cancel.setGravity(Gravity.CENTER);cancel.setMinimumHeight(dp(40));
        cancel.setPadding(dp(12),0,dp(12),0);
        cancel.setBackground(new RippleDrawable(
            ColorStateList.valueOf(accentSoft),null,
            round(0xFFFFFFFF,UiTokens.RADIUS,0)));
        bar.addView(cancel);
        TextView title=tv("全屏编辑",14,text,true);
        title.setGravity(Gravity.CENTER);
        title.setLayoutParams(new LinearLayout.LayoutParams(0,
            ViewGroup.LayoutParams.WRAP_CONTENT,1));
        bar.addView(title);
        TextView done=tv("完成",14,accent,true);
        done.setGravity(Gravity.CENTER);done.setMinimumHeight(dp(40));
        done.setPadding(dp(12),0,dp(12),0);
        done.setBackground(new RippleDrawable(
            ColorStateList.valueOf(accentSoft),null,
            round(0xFFFFFFFF,UiTokens.RADIUS,0)));
        bar.addView(done);
        root.addView(bar);root.addView(divider());
        final EditText big=new EditText(this);
        big.setText(et.getText().toString());
        big.setTextSize(14.5f);big.setTextColor(text);
        big.setHint("输入问题，可多轮追问…");
        big.setHintTextColor(dark?0xFFA7B4C6:0xFF5F6B7A);
        big.setBackground(null);big.setGravity(Gravity.TOP|Gravity.START);
        big.setPadding(dp(14),dp(10),dp(14),dp(10));
        int[] sel=AiCore.clampSelection(big.getText().toString(),
            et.getSelectionStart(),et.getSelectionEnd());
        try{big.setSelection(sel[0],sel[1]);}catch(Exception ignore){}
        big.addTextChangedListener(new android.text.TextWatcher(){
            public void beforeTextChanged(CharSequence a,int b,int c,int d){}
            public void onTextChanged(CharSequence a,int b,int c,int d){}
            public void afterTextChanged(android.text.Editable e){
                // live sync: killing the app here loses nothing
                if(!et.getText().toString().equals(e.toString())){
                    int cs=big.getSelectionStart(),ce=big.getSelectionEnd();
                    et.setText(e.toString());
                    int[] c2=AiCore.clampSelection(e.toString(),cs,ce);
                    try{et.setSelection(c2[0],c2[1]);}
                    catch(Exception ignore){}}
                drafts.put("ai:"+aiInputSession,e.toString(),
                    big.getSelectionStart(),big.getSelectionEnd());
                saveDrafts();}});
        root.addView(big,new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,0,1));
        root.addView(divider());
        LinearLayout foot=row();foot.setBackgroundColor(surface);
        foot.setPadding(dp(14),dp(8),dp(16),dp(8));
        TextView hint=tv("草稿实时保存，返回不丢失",11.5f,muted,false);
        hint.setLayoutParams(new LinearLayout.LayoutParams(0,
            ViewGroup.LayoutParams.WRAP_CONTENT,1));
        foot.addView(hint);
        Button sendB=btn(aiBusy?"停止":"发送",true);
        sendB.setLayoutParams(new LinearLayout.LayoutParams(dp(88),dp(40)));
        foot.addView(sendB);
        root.addView(foot);
        Runnable finish=()->{
            String t=big.getText().toString();
            if(!et.getText().toString().equals(t))et.setText(t);
            int[] c2=AiCore.clampSelection(t,
                big.getSelectionStart(),big.getSelectionEnd());
            drafts.put("ai:"+aiInputSession,t,c2[0],c2[1]);saveDrafts();
            dlg.dismiss();
            et.post(()->{et.requestFocus();
                try{et.setSelection(c2[0],c2[1]);}catch(Exception ignore){}});};
        cancel.setOnClickListener(v->finish.run());
        done.setOnClickListener(v->finish.run());
        dlg.setOnCancelListener(d->finish.run());
        sendB.setOnClickListener(v->{
            if(aiBusy){aiStop=true;
                if(aiConn!=null)try{aiConn.disconnect();}catch(Exception e){}
                return;}
            String t=big.getText().toString().trim();
            if(t.length()==0)return;
            drafts.clear("ai:"+aiInputSession);saveDrafts();
            et.setText("");big.setText("");
            dlg.dismiss();sendAi(t);});
        dlg.setContentView(root);
        dlg.show();
        big.post(()->{big.requestFocus();
            try{big.setSelection(sel[0],sel[1]);}catch(Exception ignore){}
            android.view.inputmethod.InputMethodManager imm=
                (android.view.inputmethod.InputMethodManager)
                getSystemService(INPUT_METHOD_SERVICE);
            if(imm!=null)imm.showSoftInput(big,
                android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT);});
    }
    void newAiSession(){
        // + = NEW empty conversation; old ones stay in history,
        // main stays pinned and is never cleared by this button
        captureAiDraft();
        AiCore.Session ns=AiCore.newSession(aiSessions);
        aiSessionId=ns.id;aiRenderLimit=AiCore.RENDER_WINDOW;
        saveAiState();showAiChat("");}
    void showAiPlusPanel(){ // YuPy 添加 sheet copy
        LinearLayout content=col();
        content.addView(sheetSec("附件"));
        LinearLayout tiles=row();
        tiles.addView(yuPlusTile("camera","拍照",()->{
            if(sheetRef[0]!=null)sheetRef[0].dismiss();pickAiAttachment("拍照");}));
        tiles.addView(yuPlusTile("image","照片",()->{
            if(sheetRef[0]!=null)sheetRef[0].dismiss();pickAiAttachment("照片");}));
        tiles.addView(yuPlusTile("edit","草图",()->{
            if(sheetRef[0]!=null)sheetRef[0].dismiss();showSketchSheet();}));
        tiles.addView(yuPlusTile("file","上传文件",()->{
            if(sheetRef[0]!=null)sheetRef[0].dismiss();pickAiAttachment("上传文件");}));
        content.addView(tiles);
        content.addView(sheetSec("工具"));
        // network search row: flat, state shown like RikkaHub
        LinearLayout searchCard=col();
        searchCard.setPadding(dp(6),dp(2),dp(6),dp(2));
        LinearLayout.LayoutParams scP=new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.WRAP_CONTENT);
        scP.topMargin=dp(2);searchCard.setLayoutParams(scP);
        LinearLayout searchRow=row();
        searchRow.setPadding(0,dp(8),0,dp(8));
        LinearLayout stx=col();
        stx.addView(tv("网络搜索",15,text,true));
        final TextView webSub=tv(aiWeb?"已开启 · 发送前查资料进上下文":"已关闭",12,muted,false);
        stx.addView(webSub);
        stx.setLayoutParams(new LinearLayout.LayoutParams(0,
            ViewGroup.LayoutParams.WRAP_CONTENT,1));
        searchRow.addView(stx);
        Switch sw=styledSwitch();sw.setMinimumHeight(dp(40));sw.setChecked(aiWeb);
        sw.setOnCheckedChangeListener((b,c)->{aiWeb=c;saveAiState();webSub.setText(c?"已开启 · 发送前查资料进上下文":"已关闭");});
        searchRow.addView(sw);
        searchCard.addView(searchRow);
        content.addView(searchCard);
        // entries card
        LinearLayout entries=col();
        entries.setPadding(dp(6),dp(2),dp(6),dp(2));
        LinearLayout.LayoutParams ep=new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.WRAP_CONTENT);
        ep.topMargin=dp(2);entries.setLayoutParams(ep);
        entries.addView(yuSheetItem("term","MCP 服务器","内置与外部工具开关",()->{
            if(sheetRef[0]!=null)sheetRef[0].dismiss();showAiMcp();}));
        entries.addView(yuDividerIndent());
        entries.addView(yuSheetItem("layers","扩展管理",
            "快捷消息、模式注入、世界书、Skills",()->{
            if(sheetRef[0]!=null)sheetRef[0].dismiss();
            showAiExtensions("quick");}));
        entries.addView(yuDividerIndent());
        entries.addView(yuSheetItem("clock","上下文保留",AiExt.keepLabel(aiKeep)+" · 手动压缩",()->{
            if(sheetRef[0]!=null)sheetRef[0].dismiss();showCompressSheet();}));
        content.addView(entries);
        showCategorizedSheet("添加","",content);
    }
    void pickAiAttachment(String kind){
        try{
            android.content.Intent it=new android.content.Intent(
                android.content.Intent.ACTION_GET_CONTENT);
            it.setType(kind.equals("上传文件")?"*/*":"image/*");
            it.addCategory(android.content.Intent.CATEGORY_OPENABLE);
            startActivityForResult(it,7411);
            aiAttach=kind+"（选择后随下一条发送）";
        }catch(Exception e){infoDialog(kind,"没有可用的文件选择器。");}
    }
    void showCompressSheet(){
        // manual only: default all; finite compresses only if user picks it
        menuDialog("上下文保留（默认全部，手动压缩）",
            new String[]{"全部保留","最近 10 轮","最近 20 轮","最近 50 轮"},
            new Runnable[]{()->{aiKeep=AiExt.KEEP_ALL;saveAiState();},
                ()->{aiKeep=10;saveAiState();},
                ()->{aiKeep=20;saveAiState();},
                ()->{aiKeep=50;saveAiState();}});
    }
    void showStarred(){
        LinearLayout list=col();int n=0;
        for(AiCore.Session sess:aiSessions)for(AiCore.Msg m:sess.msgs)if(m.starred){
            n++;
            LinearLayout r=row();r.setPadding(dp(8),dp(8),dp(6),dp(8));
            ToolIconView iv=new ToolIconView(this,"star",dark,dark?0xFFF0A020:0xFF9A5B00);
            iv.setLayoutParams(new LinearLayout.LayoutParams(dp(16),dp(16)));
            r.addView(iv);
            r.addView(spacerW(10));
            LinearLayout tx=col();
            TextView t=tv(m.role.equals("assistant")?AiCore.turnText(m):m.content,13.5f,text,false);
            t.setMaxLines(3);t.setEllipsize(null);
            t.setLineSpacing(0,1.4f);tx.addView(t);
            tx.addView(tv(sess.title+" · "+(m.role.equals("user")?"我的消息":"AI 回复"),
                11.5f,muted,false));
            tx.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT,1));
            r.addView(tx);
            final AiCore.Session fs=sess;
            r.setOnClickListener(v->{aiSessionId=fs.id;
                if(sheetRef[0]!=null)sheetRef[0].dismiss();showAiChat("");});
            list.addView(r);list.addView(yuDividerIndent());
        }
        if(n==0){
            TextView e=tv("暂无收藏。长按消息可收藏。",13,muted,false);
            e.setGravity(Gravity.CENTER);e.setPadding(0,dp(24),0,dp(24));
            list.addView(e);
        }
        showCategorizedSheet("收藏消息",n+" 条",list);
    }
    void exportAiChat(){ // YuPy export sheet: copy / share / save
        String md=AiExt.exportMarkdown(curSession());
        menuDialog("导出对话（Markdown，"+md.length()+" 字）",
            new String[]{"复制到剪贴板","分享…","保存为文件…"},
            new Runnable[]{
                ()->{ClipboardManager cm=(ClipboardManager)
                        getSystemService(CLIPBOARD_SERVICE);
                    cm.setPrimaryClip(ClipData.newPlainText("YuTracer 对话",md));
                    notify("已复制");},
                ()->{Intent i=new Intent(Intent.ACTION_SEND);
                    i.setType("text/markdown");
                    i.putExtra(Intent.EXTRA_SUBJECT,"YuTracer 对话");
                    i.putExtra(Intent.EXTRA_TEXT,md);
                    startActivity(Intent.createChooser(i,"导出对话"));},
                ()->{try{java.io.File f=new java.io.File(
                        getExternalFilesDir(null),"yutracer-chat.md");
                    java.io.FileOutputStream o=new java.io.FileOutputStream(f);
                    o.write(md.getBytes("UTF-8"));o.close();
                    infoDialog("导出对话","已保存到 "+f.getAbsolutePath());}
                    catch(Exception e){infoDialog("导出对话","保存失败："+e.getMessage());}}});
    }
    // YuPy sketch sheet: hand-draw pad, clear, attach as image note
    void showSketchSheet(){
        LinearLayout list=col();
        SketchView pad=new SketchView(this);pad.setDark(dark);
        pad.setLayoutParams(new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,dp(320)));
        pad.setBackground(round(surface,12,border));
        list.addView(pad);
        LinearLayout btns=row();btns.setPadding(0,dp(10),0,0);
        Button clear=btn("清空",false);
        clear.setOnClickListener(v->pad.clearSketch());
        btns.addView(clear);
        Button use=btn("用作附件",true);
        use.setLayoutParams(new LinearLayout.LayoutParams(0,dp(46),1));
        use.setOnClickListener(v->{
            try{java.io.File f=new java.io.File(getCacheDir(),"sketch.png");
                java.io.FileOutputStream o=new java.io.FileOutputStream(f);
                pad.bitmap().compress(Bitmap.CompressFormat.PNG,100,o);o.close();
                aiAttach="草图.png";aiAttachUri=Uri.fromFile(f).toString();
                aiAttachText="用户手绘草图（拓扑示意），请结合拓扑工具理解。";}
            catch(Exception e){aiAttach="草图";aiAttachText="用户手绘草图。";}
            if(sheetRef[0]!=null)sheetRef[0].dismiss();showAiChat("");});
        btns.addView(use);list.addView(btns);
        showCategorizedSheet("草图","手绘拓扑示意，随下一条发送",list);
    }
    // YuPy image fullscreen: pinch zoom + double-tap reset
    void showImageLarge(String uriStr){
        Dialog dlg=new Dialog(this,android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        FrameLayout fr=new FrameLayout(this);fr.setBackgroundColor(0xFF000000);
        ImageView iv=new ImageView(this);
        try{iv.setImageURI(Uri.parse(uriStr));}catch(Exception e){}
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        final float[] scale={1f};
        ScaleGestureDetector sgd=new ScaleGestureDetector(this,
            new ScaleGestureDetector.SimpleOnScaleGestureListener(){
                public boolean onScale(ScaleGestureDetector d){
                    scale[0]=Math.max(0.5f,Math.min(5f,scale[0]*d.getScaleFactor()));
                    iv.setScaleX(scale[0]);iv.setScaleY(scale[0]);return true;}});
        iv.setOnTouchListener((v,e)->{sgd.onTouchEvent(e);return true;});
        fr.addView(iv,new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.MATCH_PARENT));
        TextView close=tv("✕",16,0xFFFFFFFF,true);
        close.setPadding(dp(14),dp(12),dp(16),dp(12));
        close.setOnClickListener(v->dlg.dismiss());
        fr.addView(close,new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,ViewGroup.LayoutParams.WRAP_CONTENT,
            Gravity.TOP|Gravity.END));
        fr.setOnClickListener(v->dlg.dismiss());
        dlg.setContentView(fr);dlg.show();
    }
    void speakAi(String text){ // YuPy TTS read-aloud
        if(text==null||text.trim().length()==0)return;
        if(aiTts==null)aiTts=new android.speech.tts.TextToSpeech(this,st->{
            if(st==android.speech.tts.TextToSpeech.SUCCESS&&aiTts!=null){
                aiTts.setLanguage(java.util.Locale.CHINA);
                aiTts.speak(text,android.speech.tts.TextToSpeech.QUEUE_FLUSH,null,"ai");}});
        else aiTts.speak(text,android.speech.tts.TextToSpeech.QUEUE_FLUSH,null,"ai");
    }
    // YuPy fork: branch snapshot; active conversation stays the single
    // main one, branches swap in/out from the history drawer menu
    void forkFrom(AiCore.Msg m){
        AiCore.Session s=curSession();
        ArrayList<AiCore.Session> branches=AiCore.sessionsFromJson(
            getSharedPreferences("yutracer",MODE_PRIVATE).getString("aiBranches","[]"));
        AiCore.Session br=new AiCore.Session();
        br.id="branch"+System.currentTimeMillis();
        br.title="分支 · "+AiExt.autoTitle(AiCore.turnText(m).length()>0
            ?AiCore.turnText(m):m.content);
        synchronized(s.msgs){int i=s.msgs.indexOf(m);
            for(int k=0;k<=i&&k<s.msgs.size();k++)br.msgs.add(s.msgs.get(k));}
        branches.add(br);
        getSharedPreferences("yutracer",MODE_PRIVATE).edit()
            .putString("aiBranches",AiCore.sessionsToJson(branches)).apply();
        infoDialog("分支对话","已从这条消息创建分支（"+AiCore.turnCount(br)
            +" 轮）。在历史抽屉的「分支」里可切换，当前主对话不变。");
    }
    void showBranches(){
        ArrayList<AiCore.Session> branches=AiCore.sessionsFromJson(
            getSharedPreferences("yutracer",MODE_PRIVATE).getString("aiBranches","[]"));
        if(branches.isEmpty()){infoDialog("分支对话","暂无分支。长按一条消息可创建分支。");return;}
        String[] labels=new String[branches.size()];
        Runnable[] acts=new Runnable[branches.size()];
        for(int i=0;i<branches.size();i++){
            final AiCore.Session br=branches.get(i);
            labels[i]=br.title+"（"+AiCore.turnCount(br)+" 轮）";
            acts[i]=()->confirmDialog("切换分支",
                "用分支「"+br.title+"」替换当前主对话内容？当前内容会先存为一个分支。",
                ()->{forkFrom(curSession().msgs.isEmpty()?new AiCore.Msg("assistant","")
                        :curSession().msgs.get(curSession().msgs.size()-1));
                    synchronized(curSession().msgs){
                        curSession().msgs.clear();curSession().msgs.addAll(br.msgs);}
                    saveAiState();showAiChat("");});}
        menuDialog("分支对话",labels,acts);
    }
    void scrollAiBottom(){
        if(aiScroll!=null)aiScroll.post(()->aiScroll.fullScroll(View.FOCUS_DOWN));
    }
    void aiModelPicker(){ // YuPy: favourites first, star toggle, configured only
        if(aiProviders.isEmpty()){showAiProviders();return;}
        LinearLayout list=col();
        EditText msearch=input("搜索模型或供应商","");
        list.addView(msearch);
        LinearLayout mlist=col();list.addView(mlist);
        Runnable[] mrender=new Runnable[1];
        mrender[0]=()->{
        mlist.removeAllViews();
        String mq=msearch.getText().toString().trim().toLowerCase();
        int[] shown={0};
        // favourites section
        boolean anyFav=false;
        for(AiCore.Provider p:aiProviders)if(p.enabled&&!p.favModels.isEmpty())anyFav=true;
        if(anyFav){
            mlist.addView(tv("收藏",13,muted,true));
            for(AiCore.Provider p:aiProviders)if(p.enabled)
                for(String m:p.favModels)if(mq.length()==0||m.toLowerCase().contains(mq)||p.name.toLowerCase().contains(mq)){mlist.addView(modelRow(p,m));shown[0]++;}
            mlist.addView(divider());
        }
        for(AiCore.Provider p:aiProviders){
            if(!p.enabled)continue;
            TextView h=tv(p.name,11.5f,accent,true);h.setPadding(0,dp(8),0,dp(2));
            mlist.addView(h);
            if(p.models.isEmpty()){
                TextView e=tv("未拉取模型，点此配置",12.5f,muted,false);
                e.setPadding(dp(6),dp(8),0,dp(8));
                final AiCore.Provider fp=p;
                e.setOnClickListener(v->{if(sheetRef[0]!=null)sheetRef[0].dismiss();
                    showAiProviderEdit(fp);});
                mlist.addView(e);
            }else for(String m:p.models)if(mq.length()==0||m.toLowerCase().contains(mq)||p.name.toLowerCase().contains(mq)){mlist.addView(modelRow(p,m));shown[0]++;}
        }
        if(shown[0]==0){
            TextView e=tv(mq.length()>0?"没有匹配的模型，换个关键词试试。"
                :"还没有可用模型。\n到供应商里拉取并勾选模型，或启用已禁用的供应商。",
                13,muted,false);
            e.setLineSpacing(0,1.5f);e.setGravity(Gravity.CENTER);
            e.setPadding(dp(8),dp(24),dp(8),dp(16));mlist.addView(e);}
        TextView mg=tv("管理供应商…",13,accent,false);
        mg.setPadding(dp(6),dp(12),0,dp(8));
        mg.setOnClickListener(v->{if(sheetRef[0]!=null)sheetRef[0].dismiss();
            showAiProviders();});
        mlist.addView(mg);
        };
        msearch.addTextChangedListener(new android.text.TextWatcher(){
            public void beforeTextChanged(CharSequence c,int a,int b,int d){}
            public void onTextChanged(CharSequence c,int a,int b,int d){mrender[0].run();}
            public void afterTextChanged(android.text.Editable e){}});
        mrender[0].run();
        showCategorizedSheet("选择模型","点星标收藏，只显示已配置供应商",list);
    }
    View modelRow(AiCore.Provider p,String m){
        LinearLayout r=row();r.setMinimumHeight(dp(46));
        r.setPadding(dp(6),dp(4),dp(4),dp(4));
        boolean cur=p==currentProvider()&&m.equals(p.model);
        TextView lb=tv(m,13.5f,text,cur);lb.setSingleLine(true);
        lb.setEllipsize(null);
        lb.setLayoutParams(new LinearLayout.LayoutParams(0,
            ViewGroup.LayoutParams.WRAP_CONTENT,1));
        r.addView(lb);
        if(cur){r.addView(tagChip("当前",onAccent,accentFill));r.addView(spacerW(4));}
        boolean fav=p.favModels.contains(m);
        ToolIconView star=new ToolIconView(this,"star",dark,
            fav?(dark?0xFFF0A020:0xFF9A5B00):muted);
        star.setContentDescription(fav?"取消收藏":"收藏模型");
        star.setLayoutParams(new LinearLayout.LayoutParams(dp(40),dp(40)));
        star.setOnClickListener(v->{
            if(p.favModels.contains(m))p.favModels.remove(m);else p.favModels.add(m);
            saveAiState();if(sheetRef[0]!=null)sheetRef[0].dismiss();aiModelPicker();});
        r.addView(star);
        r.setOnClickListener(v->{
            p.model=m;setCurrentProvider(p);saveAiState();
            if(sheetRef[0]!=null)sheetRef[0].dismiss();showAiChat("");});
        return r;
    }
    // YuPy history drawer copy: scrim + left panel min(320,86%),
    // head+close, search, +新建对话, 清空所有 red-soft, list,
    // 上下文压缩 usage card at bottom.
    FrameLayout aiHistOverlay=null;
    LinearLayout aiHistPanel=null;View aiHistScrim=null;
    float aiHistDownX=0,aiHistDownY=0;boolean aiHistDragging=false;
    void closeAiHistory(){
        if(aiHistOverlay==null)return;
        final FrameLayout ov=aiHistOverlay;
        final LinearLayout panel=aiHistPanel;final View scrim=aiHistScrim;
        aiHistOverlay=null;aiHistPanel=null;aiHistScrim=null;
        aiHistDragging=false;
        if(scrim!=null)scrim.animate().alpha(0f).setDuration(200).start();
        if(panel!=null)panel.animate().translationX(-panel.getWidth())
            .setDuration(220).withEndAction(()->{
                if(ov.getParent()!=null)
                    ((ViewGroup)ov.getParent()).removeView(ov);}).start();
        else if(ov.getParent()!=null)
            ((ViewGroup)ov.getParent()).removeView(ov);
    }
    void showAiHistory(){showAiHistoryDrawer();}
    void showAiHistoryDrawer(){draftScope="page:aihistory";
        closeAiHistory();
        ViewGroup content=(ViewGroup)findViewById(android.R.id.content);
        if(content==null||content.getChildCount()==0)return;
        FrameLayout root=(FrameLayout)content.getChildAt(0);
        aiHistOverlay=new FrameLayout(this);
        View scrim=new View(this);scrim.setBackgroundColor(0x660A1420);
        scrim.setAlpha(0f);aiHistScrim=scrim;
        scrim.setOnClickListener(v->closeAiHistory());
        aiHistOverlay.addView(scrim,new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.MATCH_PARENT));
        int screenW=getResources().getDisplayMetrics().widthPixels;
        int width=Math.min(dp(320),(int)(screenW*0.86f));
        LinearLayout drawer=col();drawer.setBackground(drawerBg());
        drawer.setElevation(dp(16));drawer.setClipToOutline(true);
        aiHistPanel=drawer;
        drawer.setPadding(dp(12),dp(8),dp(12),dp(10));
        LinearLayout head=row();
        TextView ht=tv("历史对话",15,text,true);
        ht.setLayoutParams(new LinearLayout.LayoutParams(0,
            ViewGroup.LayoutParams.WRAP_CONTENT,1));
        head.addView(ht);
        ToolIconView closeBtn=yuIconBtn("close");
        closeBtn.setOnClickListener(v->closeAiHistory());
        head.addView(closeBtn);drawer.addView(head);
        EditText search=input("搜索对话","");
        search.setPadding(dp(12),0,dp(12),0);
        LinearLayout.LayoutParams searchP=new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.WRAP_CONTENT);
        searchP.topMargin=dp(6);drawer.addView(search,searchP);
        Button newBtn=btn("+  新建对话",true);
        LinearLayout.LayoutParams newP=new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,dp(40));
        newP.topMargin=dp(6);newBtn.setLayoutParams(newP);
        newBtn.setOnClickListener(v->{closeAiHistory();newAiSession();});
        drawer.addView(newBtn);
        TextView clearAll=tv("清空所有对话（主对话除外）",13,
            danger,true);
        clearAll.setGravity(Gravity.CENTER);
        clearAll.setPadding(dp(10),dp(9),dp(10),dp(9));
        clearAll.setBackground(flatTint(dark?0xFF40242B:0xFFFDECEC));
        clearAll.setMinimumHeight(dp(40));
        LinearLayout.LayoutParams clearP=new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.WRAP_CONTENT);
        clearP.topMargin=dp(6);clearAll.setLayoutParams(clearP);
        clearAll.setOnClickListener(v->confirmDialog("清空所有对话？",
            "除主对话外的全部会话将被删除，不可恢复。",()->{
                aiSessions.removeIf(x->!x.pinned);aiSessionId="main";
                saveAiState();closeAiHistory();showAiChat("");}));
        drawer.addView(clearAll);
        LinearLayout list=col();list.setPadding(0,dp(6),0,dp(10));
        ScrollView listScroll=new ScrollView(this);
        listScroll.setVerticalScrollBarEnabled(false);
        listScroll.addView(list);
        drawer.addView(listScroll,new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,0,1));
        Runnable[] render=new Runnable[1];
        render[0]=()->{
            list.removeAllViews();
            String q=search.getText().toString().trim();
            int shown=0;
            for(AiCore.Session sess:aiSessions){
                if(q.length()>0&&!sess.title.contains(q))continue;
                shown++;
                boolean cur=sess.id.equals(aiSessionId);
                LinearLayout r=row();r.setMinimumHeight(dp(48));
                r.setPadding(dp(8),dp(4),dp(2),dp(4));
                if(cur)r.setBackground(round(accentSoft,6,0));
                else r.setBackground(new RippleDrawable(
                    ColorStateList.valueOf(accentSoft),null,round(0xFFFFFFFF,12,0)));
                LinearLayout tx=col();
                TextView tt=tv(sess.title+(sess.pinned&&!sess.title.contains("主对话")?"（主对话）":""),
                    13.5f,text,cur||sess.pinned);
                tt.setSingleLine(true);
                tt.setEllipsize(null);
                tx.addView(tt);
                tx.addView(tv(AiCore.turnCount(sess)+" 轮对话",11.5f,muted,false));
                tx.setLayoutParams(new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT,1));
                r.addView(tx);
                final AiCore.Session fs=sess;
                ToolIconView dots=yuIconBtn("overflow");
                dots.setLayoutParams(new LinearLayout.LayoutParams(dp(40),dp(40)));
                dots.setOnClickListener(v->{
                    if(fs.pinned)yuMenu(v,"主对话",
                        new String[][]{{"close","清空内容",""}},
                        new Runnable[]{()->confirmDialog("清空主对话？",
                            "主对话只能清空，不能删除。全部消息将被清空。",()->{
                                fs.msgs.clear();saveAiState();
                                closeAiHistory();showAiChat("");})});
                    else yuMenu(v,fs.title,
                        new String[][]{{"edit","重命名",""},
                            {"spark","AI 生成标题",""},
                            {"trash","删除会话","","danger"}},
                        new Runnable[]{
                            ()->inputDialog("重命名","会话名",fs.title,n->{
                                if(n.length()>0)fs.title=n;saveAiState();
                                render[0].run();}),
                            ()->{for(AiCore.Msg mm:fs.msgs)
                                    if(mm.role.equals("user")){
                                        fs.title=AiExt.autoTitle(mm.content);break;}
                                saveAiState();render[0].run();},
                            ()->confirmDialog("删除会话","删除「"+fs.title+"」？",()->{
                                aiSessions.remove(fs);
                                if(aiSessionId.equals(fs.id))aiSessionId="main";
                                saveAiState();render[0].run();})});
                });
                r.addView(dots);
                r.setOnClickListener(v->{aiSessionId=fs.id;saveAiState();
                    closeAiHistory();showAiChat("");});
                LinearLayout.LayoutParams rp=new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.WRAP_CONTENT);
                rp.topMargin=dp(2);r.setLayoutParams(rp);
                list.addView(r);
            }
            if(shown==0){
                TextView e=tv(q.length()==0
                    ?"还没有历史对话\n聊几句后会自动保存在这里":"没有找到匹配的对话",
                    13,muted,false);
                e.setGravity(Gravity.CENTER);e.setLineSpacing(0,1.5f);
                e.setPadding(0,dp(28),0,dp(28));list.addView(e);
            }
        };
        search.addTextChangedListener(new android.text.TextWatcher(){
            public void beforeTextChanged(CharSequence c,int a,int b,int d){}
            public void onTextChanged(CharSequence c,int a,int b,int d){
                search.removeCallbacks(render[0]);
                search.postDelayed(render[0],160);}
            public void afterTextChanged(android.text.Editable e){}});
        render[0].run();
        LinearLayout usage=col();
        usage.setBackground(flatBg());
        usage.setPadding(dp(12),dp(8),dp(12),dp(8));
        usage.addView(tv("上下文保留",13,text,true));
        TextView ut=tv((aiKeep<=0?"全部保留":"保留最近 "+aiKeep+" 条")+" · 点这里设置",
            13,muted,false);
        LinearLayout.LayoutParams utP=new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.WRAP_CONTENT);
        utP.topMargin=dp(5);usage.addView(ut,utP);
        usage.setOnClickListener(v->{closeAiHistory();showCompressSheet();});
        LinearLayout.LayoutParams usageP=new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.WRAP_CONTENT);
        usageP.topMargin=dp(8);usage.setLayoutParams(usageP);
        drawer.addView(usage);
        FrameLayout.LayoutParams dp2=new FrameLayout.LayoutParams(
            width,ViewGroup.LayoutParams.MATCH_PARENT,Gravity.START);
        aiHistOverlay.addView(drawer,dp2);
        drawer.setTranslationX(-width);
        scrim.animate().alpha(1f).setDuration(220).start();
        drawer.animate().translationX(0).setDuration(220)
            .setInterpolator(new android.view.animation.DecelerateInterpolator())
            .start();
        root.addView(aiHistOverlay,new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.MATCH_PARENT));
    }
    TextView aiCtxRow; TextView aiSpeedRow;
    // v2.9.6: expanded tool folds / tool details survive re-renders
    final java.util.HashSet<String> aiToolOpen=new java.util.HashSet<String>();
    // v2.7.5: one AI turn = one reply block. Thinking/text/tool segments
    // render in order inside the block; the action row appears ONCE at
    // the very end, only after the turn completes.
    LinearLayout quickRow(View left,View right){
        LinearLayout r=row();r.setGravity(Gravity.TOP);
        r.addView(left,new LinearLayout.LayoutParams(0,
            ViewGroup.LayoutParams.WRAP_CONTENT,1));
        r.addView(spacerW(10));
        r.addView(right,new LinearLayout.LayoutParams(0,
            ViewGroup.LayoutParams.WRAP_CONTENT,1));
        return r;}
    View quickCard(String icon,String title,String sub,String prompt){
        LinearLayout card=col();
        card.setBackground(flatBg());
        card.setPadding(dp(6),dp(8),dp(6),dp(8));
        card.setMinimumHeight(dp(44));
        ToolIconView iv=new ToolIconView(this,icon,dark,
            dark?0xFFA8CCFF:0xFF1756C4);
        card.addView(iv,new LinearLayout.LayoutParams(dp(20),dp(20)));
        TextView t=tv(title,14,text,true);
        LinearLayout.LayoutParams tp=new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.WRAP_CONTENT);
        tp.topMargin=dp(6);card.addView(t,tp);
        TextView st=tv(sub,12,muted,false);
        LinearLayout.LayoutParams sp3=new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.WRAP_CONTENT);
        sp3.topMargin=dp(3);card.addView(st,sp3);
        card.setOnClickListener(v->sendAi(prompt));
        return card;}
    View turnBlock(AiCore.Msg m){
        LinearLayout block=col();
        ArrayList<AiCore.Seg> segs=AiCore.segsSnapshot(m);
        if(segs.isEmpty())segs.add(AiCore.assistantSeg(
            m.content,m.thinking,m.thinkMs,m.toolCallsJson));
        // v2.9.8: each contiguous tool run folds in place into
        // ONE line with that run's total (never across text/
        // thinking, never two-per-fold); latest 2 cards exposed.
        // Adjacent thinking segments merge into one line likewise.
        boolean[] toolVis=AiCore.toolVisible(segs);
        int[] foldCounts=AiCore.toolFoldLineCounts(segs);
        java.util.HashMap<Integer,AiCore.ThinkGroup> thinkGroups=
            AiCore.thinkGroups(segs);
        boolean[] thinkSkip=AiCore.thinkSkip(segs);
        String turnKey=System.identityHashCode(m)+":";
        final java.util.HashMap<Integer,ArrayList<LinearLayout>> foldBoxes=
            new java.util.HashMap<Integer,ArrayList<LinearLayout>>();
        final java.util.HashMap<Integer,ArrayList<Integer>> foldIdx=
            new java.util.HashMap<Integer,ArrayList<Integer>>();
        final java.util.HashSet<Integer> foldBuilt=new java.util.HashSet<Integer>();
        int foldOwner=-1;
        for(int si=0;si<segs.size();si++){
            AiCore.Seg g=segs.get(si);
            if(g==aiLiveSeg)continue; // shown by live streaming box
            if(g.kind.equals("tool")){
                if(toolVis[si]){
                    block.addView(toolCard(g,turnKey+si));
                    if(g.toolName.equals("web_search"))
                        addSourceCards(block,g.content);
                }else{
                    if(foldCounts[si]>0){
                        foldOwner=si;
                        final int owner=si,foldN=foldCounts[si];
                        final String foldKey=turnKey+"fold:"+owner;
                        foldBoxes.put(owner,new ArrayList<LinearLayout>());
                        foldIdx.put(owner,new ArrayList<Integer>());
                        final TextView fold=tv("",11.5f,muted,false);
                        fold.setPadding(dp(2),dp(2),0,dp(2));
                        fold.setMinimumHeight(dp(UiTokens.TOOL_ROW_DP));
                        fold.setGravity(Gravity.CENTER_VERTICAL);
                        boolean open0=aiToolOpen.contains(foldKey);
                        fold.setText((open0?"▾ ":"▸ ")+"更早的 "+foldN+" 次工具调用");
                        fold.setOnClickListener(v->{
                            boolean open=aiToolOpen.contains(foldKey);
                            if(open)aiToolOpen.remove(foldKey);
                            else aiToolOpen.add(foldKey);
                            fold.setText((open?"▸ ":"▾ ")+"更早的 "+foldN+" 次工具调用");
                            ArrayList<LinearLayout> boxes=foldBoxes.get(owner);
                            ArrayList<Integer> idxs=foldIdx.get(owner);
                            if(!open&&!foldBuilt.contains(owner)){
                                foldBuilt.add(owner);
                                for(int bi=0;bi<boxes.size();bi++){
                                    AiCore.Seg fg=segs.get(idxs.get(bi));
                                    boxes.get(bi).addView(
                                        toolCard(fg,turnKey+idxs.get(bi)));
                                    if(fg.toolName.equals("web_search"))
                                        addSourceCards(boxes.get(bi),fg.content);}}
                            for(LinearLayout fb:boxes)
                                fb.setVisibility(open?View.GONE:View.VISIBLE);});
                        block.addView(fold);
                    }
                    LinearLayout foldBox=col();
                    String foldKey=turnKey+"fold:"+foldOwner;
                    boolean open0=aiToolOpen.contains(foldKey);
                    if(open0){
                        foldBox.addView(toolCard(g,turnKey+si));
                        if(g.toolName.equals("web_search"))
                            addSourceCards(foldBox,g.content);
                        foldBuilt.add(foldOwner);
                    }
                    foldBox.setVisibility(open0?View.VISIBLE:View.GONE);
                    if(foldBoxes.containsKey(foldOwner)){
                        foldBoxes.get(foldOwner).add(foldBox);
                        foldIdx.get(foldOwner).add(si);}
                    block.addView(foldBox);
                }
            }else if(g.kind.equals("assistant")){
                AiCore.ThinkGroup tg=thinkGroups.get(si);
                if(tg!=null){
                    final String label="已思考 "+Md.fmtThink(tg.ms);
                    LinearLayout thRow=row();
                    thRow.setMinimumHeight(dp(UiTokens.THINK_ROW_DP));
                    thRow.setPadding(dp(2),dp(2),0,dp(2));
                    final ToolIconView thChev=new ToolIconView(
                        this,"chevron",dark,muted);
                    thChev.setLayoutParams(new LinearLayout.LayoutParams(
                        dp(UiTokens.CHEVRON_DP),dp(UiTokens.CHEVRON_DP)));
                    thRow.addView(thChev);
                    TextView th=tv(label,11.5f,muted,false);
                    th.setPadding(dp(4),0,0,0);
                    thRow.addView(th);
                    TextView thBody=tv(tg.body,12,muted,false);
                    thBody.setLineSpacing(0,1.4f);thBody.setVisibility(View.GONE);
                    thBody.setTextIsSelectable(true);
                    thBody.setBackground(thinkBg());
                    thBody.setPadding(dp(10),dp(6),dp(10),dp(6));
                    thRow.setOnClickListener(v->{
                        boolean open=thBody.getVisibility()==View.VISIBLE;
                        thBody.setVisibility(open?View.GONE:View.VISIBLE);
                        thChev.setRotation(open?0f:90f);});
                    block.addView(thRow);block.addView(thBody);
                }
                if(g.content.trim().length()>0){
                    LinearLayout box=col();
                    box.setPadding(dp(2),dp(3),dp(2),dp(1));
                    addMarkdown(box,g.content);
                    final AiCore.Msg fm=m;
                    box.setOnLongClickListener(v->{msgSheet(fm);return true;});
                    block.addView(box);
                }
            }
            // nudge segments are wire-only, never displayed
        }
        if(m.done&&AiCore.turnText(m).trim().length()>0){
            block.addView(msgActions(m));
            // figure-2 token line: small grey, under the action row
            TextView tl=tv("◔ "+AiCore.tokenLine(m),11,muted,false);
            tl.setSingleLine(true);tl.setEllipsize(null);
            tl.setPadding(dp(2),0,0,dp(4));
            block.addView(tl);}
        return block;
    }
    void addSourceCards(LinearLayout block,String content){
        java.util.regex.Matcher mm=java.util.regex.Pattern
            .compile("https?://[^\\s）)]+").matcher(content==null?"":content);
        java.util.LinkedHashSet<String> urls=new java.util.LinkedHashSet<String>();
        while(mm.find()&&urls.size()<5)urls.add(mm.group());
        for(String u:urls){
            TextView c=tv("来源 · "+u,11.5f,accent,false);
            c.setSingleLine(true);c.setEllipsize(null);
            c.setPadding(dp(10),dp(7),dp(10),dp(7));
            c.setBackground(flatBg());
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0,dp(3),0,dp(3));c.setLayoutParams(lp);
            final String fu=u;
            c.setOnClickListener(v->{try{startActivity(
                new Intent(Intent.ACTION_VIEW,Uri.parse(fu)));}catch(Exception e){}});
            block.addView(c);}
    }
    int[] usageCached(){
        int key=0;
        for(AiCore.Session s:aiSessions){key=key*31+s.msgs.size();
            for(AiCore.Msg m:s.msgs)key=key*31+m.tokIn+m.tokOut
                +(m.content==null?0:m.content.length());}
        if(aiUsageCache!=null&&key==aiUsageCacheKey&&!aiBusy)
            return aiUsageCache;
        aiUsageCache=AiExt.usage(aiSessions);aiUsageCacheKey=key;
        return aiUsageCache;}
    void preparseAi(){
        // background pre-parse markdown of recent turns into Md cache
        final ArrayList<AiCore.Msg> snap=AiCore.snapshot(curSession());
        new Thread(()->{
            int from=Math.max(0,snap.size()-AiCore.RENDER_WINDOW*2);
            for(int i=from;i<snap.size();i++){
                AiCore.Msg m=snap.get(i);
                if(m.role.equals("assistant"))
                    Md.parseCached(AiCore.turnText(m));}}).start();}
    void renderAiMsgs(){
        if(aiMsgBox==null)return;
        if(aiCtxRow!=null){int[] uu=usageCached();
            aiCtxRow.setText(AiExt.contextRow(
                AiCore.turnCount(curSession()),aiKeep,uu[0],uu[1],uu.length>3&&uu[3]>0));}
        aiMsgBox.removeAllViews();
        AiCore.Session s=curSession();
        ArrayList<AiCore.Msg> msgs=AiCore.snapshot(s);
        if(msgs.isEmpty()){
            // YuPy emptyState exact: icon56 r20 pad13, hello18, sub13,
            // grid top22, quick cards pad14/13 icon32 r9, rows gap10
            LinearLayout colE=col();colE.setGravity(Gravity.CENTER_HORIZONTAL);
            colE.setPadding(dp(4),dp(12),dp(4),dp(8));
            ToolIconView eicon=new ToolIconView(this,"spark",dark,accent);
            eicon.setBackground(round(accentSoft,UiTokens.RADIUS,0));
            eicon.setPadding(dp(11),dp(11),dp(11),dp(11));
            colE.addView(eicon,new LinearLayout.LayoutParams(dp(48),dp(48)));
            AiExt.Assistant ea=curAssistant();
            TextView hello=tv("你好，我是"+(ea!=null&&ea.name.length()>0?ea.name:"AI 助手"),
                18,text,true);
            LinearLayout.LayoutParams hp=new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,ViewGroup.LayoutParams.WRAP_CONTENT);
            hp.topMargin=dp(10);colE.addView(hello,hp);
            AiCore.Provider cp0=currentProvider();
            TextView sub=tv(cp0==null||cp0.model.length()==0
                ?"添加供应商并选择模型后，即可让我分析拓扑、排查不通。"
                :"分析拓扑、排查不通、生成并下发配置，\n支持多轮追问，工具开启时能直接操作画板。",
                13,muted,false);
            sub.setGravity(Gravity.CENTER);sub.setLineSpacing(0,1.4f);
            LinearLayout.LayoutParams sp2=new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,ViewGroup.LayoutParams.WRAP_CONTENT);
            sp2.topMargin=dp(8);colE.addView(sub,sp2);
            LinearLayout grid=col();
            LinearLayout.LayoutParams gp=new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.WRAP_CONTENT);
            gp.topMargin=dp(14);
            grid.addView(quickRow(
                quickCard("term","分析当前拓扑","指出配置问题",
                    "分析当前拓扑：先用 get_topology 读取，再指出配置问题与改进建议。"),
                quickCard("help","排查不通","逐段找断点",
                    "帮我排查连通性：先读拓扑，逐段 ping_test 找断点，修复后复测。")));
            LinearLayout second=quickRow(
                quickCard("plus","生成配置命令","下发并验证",
                    "根据当前拓扑与实验目标，生成需要的 IOS 配置命令并直接用工具下发验证。"),
                quickCard("spark","检查实验","逐项修复复测",
                    "用 check_lab 检查当前实验完成情况，没过的逐项帮我修复并复测。"));
            LinearLayout.LayoutParams secondP=new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.WRAP_CONTENT);
            secondP.topMargin=dp(6);grid.addView(second,secondP);
            colE.addView(grid,gp);
            aiMsgBox.addView(colE);
        }
        int renderFrom=AiCore.renderFrom(msgs.size(),aiRenderLimit);
        if(renderFrom>0){
            TextView more=tv("↑ 加载更早的 "+renderFrom+" 条（上滑自动加载）",
                12,accent,true);
            more.setGravity(Gravity.CENTER);
            more.setPadding(0,dp(8),0,dp(8));more.setMinimumHeight(dp(40));
            more.setOnClickListener(v->{
                aiRenderLimit+=AiCore.RENDER_WINDOW;renderAiMsgs();});
            aiMsgBox.addView(more);}
        for(int mi=renderFrom;mi<msgs.size();mi++){
            AiCore.Msg m=msgs.get(mi);
            if(m.role.equals("user")){
                if(AiCore.isNudge(m))continue;
                LinearLayout wrap=row();wrap.setGravity(Gravity.END);
                // YuPy userBubble exact: 15sp white, BLUE r16, pad14/10, left52
                String disp=AiCore.displayContent(m);
                final boolean longMsg=disp.length()>600;
                TextView b=tv(longMsg?disp.substring(0,600)+"…":disp,
                    14.5f,0xFFFFFFFF,false);
                b.setLineSpacing(0,1.35f);
                b.setBackground(round(accentFill,UiTokens.RADIUS,0));
                b.setPadding(dp(12),dp(7),dp(12),dp(7));
                LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,ViewGroup.LayoutParams.WRAP_CONTENT);
                lp.setMargins(dp(48),dp(2),0,dp(2));b.setLayoutParams(lp);
                final AiCore.Msg fm=m;
                b.setOnLongClickListener(v->{msgSheet(fm);return true;});
                wrap.addView(b);aiMsgBox.addView(wrap);
                if(longMsg){
                    LinearLayout ex=row();ex.setGravity(Gravity.END);
                    TextView ext=tv("展开全文",11,muted,false);
                    ext.setPadding(dp(4),dp(2),dp(2),dp(6));
                    final String full=disp;
                    ext.setOnClickListener(v->{
                        boolean open=ext.getText().toString().equals("收起");
                        b.setText(open?full.substring(0,600)+"…":full);
                        ext.setText(open?"展开全文":"收起");});
                    ex.addView(ext);aiMsgBox.addView(ex);
                }
            }else if(m.role.equals("assistant")){
                aiMsgBox.addView(turnBlock(m));
            }
            // legacy tool msgs are merged into turns on load; never split
        }
        if(aiBusy){
            if(aiThinkStartAt==0)aiThinkStartAt=System.currentTimeMillis();
            LinearLayout thRow=row();
            thRow.setMinimumHeight(dp(UiTokens.THINK_ROW_DP));
            thRow.setPadding(dp(2),dp(2),0,dp(2));
            final ToolIconView liveChev=new ToolIconView(
                this,"chevron",dark,muted);
            liveChev.setRotation(aiLiveThinkOpen?90f:0f);
            liveChev.setLayoutParams(new LinearLayout.LayoutParams(
                dp(UiTokens.CHEVRON_DP),dp(UiTokens.CHEVRON_DP)));
            thRow.addView(liveChev);
            TextView th=tv("思考中 "+Md.fmtThink(
                System.currentTimeMillis()-aiThinkStartAt),11.5f,muted,false);
            th.setPadding(dp(4),0,0,0);
            thRow.addView(th);
            TextView thBody=tv("",12,muted,false);
            thBody.setLineSpacing(0,1.4f);
            thBody.setVisibility(aiLiveThinkOpen?View.VISIBLE:View.GONE);
            thBody.setTextIsSelectable(true);
            thBody.setBackground(thinkBg());
            thBody.setPadding(dp(10),dp(6),dp(10),dp(6));
            thRow.setOnClickListener(v->{
                aiLiveThinkOpen=!aiLiveThinkOpen;
                liveChev.setRotation(aiLiveThinkOpen?90f:0f);
                thBody.setVisibility(aiLiveThinkOpen?View.VISIBLE:View.GONE);});
            aiLiveThink=th;aiLiveThinkBody=thBody;
            aiMsgBox.addView(thRow);aiMsgBox.addView(thBody);
            TextView spd=tv("",11,muted,false);
            spd.setPadding(dp(2),dp(1),0,dp(1));aiSpeedRow=spd;
            aiMsgBox.addView(spd);
            LinearLayout liveMd=col();
            liveMd.setPadding(dp(2),dp(2),dp(2),dp(2));
            aiLiveMd=liveMd;aiLiveBlocks=new ArrayList<Md.Block>();
            aiMsgBox.addView(liveMd);
            // seed from persisted live segment after page rebuild
            if(aiLiveSeg!=null){
                if(aiLiveSeg.thinking.length()>0)
                    thBody.setText(aiLiveSeg.thinking);
                if(aiLiveSeg.content.length()>0)
                    renderMdInto(liveMd,aiLiveSeg.content,true);}
            aiTick.removeCallbacks(aiTickTask);
            aiTick.post(aiTickTask);
        }else{aiLiveThink=null;aiLiveMd=null;aiThinkStartAt=0;
            aiLiveThinkOpen=false;
            if(aiCanContinue.equals(s.id)&&!msgs.isEmpty()){
                TextView cont=tv("▶ 继续完成刚才的任务",13,0xFFFFFFFF,true);
                cont.setGravity(Gravity.CENTER);cont.setSingleLine(true);
                cont.setPadding(dp(14),0,dp(14),0);
                cont.setBackground(round(accentFill,UiTokens.RADIUS,0));
                LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,dp(40));
                cp.setMargins(dp(2),dp(6),0,dp(4));cont.setLayoutParams(cp);
                cont.setOnClickListener(v->continueAi());
                aiMsgBox.addView(cont);
            }}
        if(!aiLoadingEarlier)scrollAiBottom();
    }
    TextView sectionLabel(String t){
        TextView v=tv(t,12,muted,true);v.setPadding(0,dp(14),0,dp(6));return v;}
    // v2.9.9 tool detail bottom window (Yue screenshot): big title
    // 工具调用 / 调用工具 <name> / json code block (download+copy) /
    // 调用结果 / json code block. Light+dark via theme tokens.
    android.text.SpannableStringBuilder jsonSpans(String json){
        android.text.SpannableStringBuilder b=
            new android.text.SpannableStringBuilder(json);
        int keyC=dark?0xFFFFC46B:0xFF9A5B00;      // keys amber
        int strC=dark?0xFF7EE2A0:0xFF177245;      // strings green
        int litC=dark?0xFFF2A3C0:0xFFB03060;      // true/false/null/num
        java.util.regex.Matcher mt=java.util.regex.Pattern.compile(
            "\"(?:\\\\.|[^\"\\\\])*\"(\\s*:)?|\\b(?:true|false|null)\\b|-?\\d+(?:\\.\\d+)?(?:[eE][+-]?\\d+)?")
            .matcher(json);
        while(mt.find()){
            int c=mt.group().startsWith("\"")
                ?(mt.group(1)!=null?keyC:strC):litC;
            int en=mt.end()-(mt.group(1)!=null?mt.group(1).length():0);
            b.setSpan(new android.text.style.ForegroundColorSpan(c),
                mt.start(),en,33);
        }
        return b;
    }
    View toolJsonBlock(final String json,final String fileName){
        LinearLayout cb=col();
        cb.setBackground(round(dark?0xFF111927:0xFFF1EFE7,UiTokens.RADIUS,border));
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0,dp(8),0,dp(4));cb.setLayoutParams(lp);
        LinearLayout head=row();
        head.setBackground(round(dark?0xFF1A2434:0xFFE7E2D4,UiTokens.RADIUS,0));
        head.setPadding(dp(10),dp(2),dp(4),dp(2));
        TextView lang=tv("json",13,muted,false);
        lang.setTypeface(Typeface.MONOSPACE);
        lang.setLayoutParams(new LinearLayout.LayoutParams(0,
            ViewGroup.LayoutParams.WRAP_CONTENT,1));
        head.addView(lang);
        ToolIconView dl=new ToolIconView(this,"import",dark,muted);
        dl.setLayoutParams(new LinearLayout.LayoutParams(dp(40),dp(40)));
        dl.setContentDescription("下载");
        dl.setOnClickListener(v->{
            pendingToolJson=json;
            Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);
            i.setType("application/json");
            i.putExtra(Intent.EXTRA_TITLE,fileName);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            try{startActivityForResult(i,REQ_TOOL_JSON);}
            catch(Exception e){pendingToolJson="";
                infoDialog("下载","没有可用的文件管理器");}});
        head.addView(dl);
        final ToolIconView cp=new ToolIconView(this,"copy",dark,muted);
        cp.setLayoutParams(new LinearLayout.LayoutParams(dp(40),dp(40)));
        cp.setContentDescription("复制");
        cp.setOnClickListener(v->{
            ClipboardManager cm=(ClipboardManager)getSystemService(CLIPBOARD_SERVICE);
            cm.setPrimaryClip(ClipData.newPlainText("工具调用 JSON",json));
            cp.setAlpha(0.35f);
            animHandler.postDelayed(()->cp.setAlpha(1f),900);});
        head.addView(cp);
        cb.addView(head);
        TextView cv=tv("",12.5f,text,false);
        cv.setText(jsonSpans(json));
        cv.setTypeface(Typeface.MONOSPACE);
        cv.setLineSpacing(0,1.4f);cv.setTextIsSelectable(true);
        cv.setHorizontallyScrolling(true);
        cv.setPadding(dp(10),dp(6),dp(10),dp(8));
        HorizontalScrollView hs=hScroll(cv);
        cb.addView(hs);
        return cb;
    }
    void showToolDetail(AiCore.Seg m){
        boolean fail=m.content.startsWith("错误")||m.content.startsWith("已拒绝");
        LinearLayout box=col();
        GradientDrawable bgd=new GradientDrawable();bgd.setColor(surface);
        bgd.setCornerRadii(new float[]{dp(24),dp(24),dp(24),dp(24),0,0,0,0});
        box.setBackground(bgd);box.setPadding(dp(14),dp(6),dp(14),dp(12));
        View handle=new View(this);handle.setBackground(round(border,3,0));
        LinearLayout.LayoutParams hlp=new LinearLayout.LayoutParams(dp(44),dp(5));
        hlp.gravity=Gravity.CENTER_HORIZONTAL;hlp.setMargins(0,dp(2),0,dp(8));
        handle.setLayoutParams(hlp);box.addView(handle);
        LinearLayout body=col();
        TextView title=tv("工具调用",17,text,true);
        body.addView(title);
        LinearLayout callRow=row();callRow.setPadding(0,dp(8),0,0);
        TextView call=tv("调用工具 "+m.toolName,14,text,false);
        call.setLayoutParams(new LinearLayout.LayoutParams(0,
            ViewGroup.LayoutParams.WRAP_CONTENT,1));
        callRow.addView(call);
        TextView st=tv(fail?"失败":"成功",12,fail?danger:success,true);
        st.setBackground(flatTint(accentSoft));
        st.setPadding(dp(12),dp(5),dp(12),dp(5));
        callRow.addView(st);
        body.addView(callRow);
        body.addView(toolJsonBlock(Json.argsJson(m.toolArgs),
            m.toolName+"-args.json"));
        TextView res=tv("调用结果",14,text,false);
        res.setPadding(0,dp(10),0,0);
        body.addView(res);
        body.addView(toolJsonBlock(Json.resultJson(m.content,fail),
            m.toolName+"-result.json"));
        ScrollView sv=scroll(body);
        int maxH=(int)(getResources().getDisplayMetrics().heightPixels*0.82f);
        sv.setLayoutParams(new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.WRAP_CONTENT));
        box.addView(sv);
        AlertDialog dlg=showSheet(box);
        sheetRef[0]=dlg;
        box.post(()->{if(box.getHeight()>maxH)
            sv.getLayoutParams().height=maxH-dp(40);});
    }
    View msgActions(AiCore.Msg m){
        LinearLayout r=row();r.setPadding(dp(2),0,0,dp(2));
        String[][] acts={{"复制","copy"},{"引用","quote"},
            {m.starred?"已收藏":"收藏","star"},{"重新生成","regen"}};
        r.setMinimumHeight(dp(36));
        for(String[] a:acts){
            LinearLayout cell=row();cell.setMinimumHeight(dp(36));
            cell.setGravity(android.view.Gravity.CENTER_VERTICAL);
            if(a[1].equals("star")){
                ToolIconView siv=new ToolIconView(this,"star",dark,
                    m.starred?(dark?0xFFF0A020:0xFF9A5B00):muted);
                siv.setLayoutParams(new LinearLayout.LayoutParams(dp(16),dp(16)));
                cell.addView(siv);}
            TextView t=tv(a[0],11,m.starred&&a[1].equals("star")
                ?(dark?0xFFF0A020:0xFF9A5B00):muted,false);
            t.setPadding(dp(2),dp(2),dp(12),dp(2));
            cell.addView(t);
            final String k=a[1];
            cell.setOnClickListener(v->{
                if(k.equals("copy")){
                    ClipboardManager cm=(ClipboardManager)getSystemService(CLIPBOARD_SERVICE);
                    cm.setPrimaryClip(ClipData.newPlainText("AI 回复",AiCore.turnText(m)));
                    t.setText("已复制");
                }else if(k.equals("quote")){
                    String qt=AiCore.turnText(m);
                    aiQuote=qt.length()>60?qt.substring(0,60)+"…":qt;
                    showAiChat("");
                }else if(k.equals("regen")){regenerateFrom(m);
                }else{m.starred=!m.starred;saveAiState();renderAiMsgs();}
            });
            r.addView(cell);
        }
        return r;
    }
    View toolCard(AiCore.Seg m,String key){
        // flat tool row: hairline below, tap opens bottom window
        LinearLayout card=col();
        card.setBackground(flatBg());
        card.setMinimumHeight(dp(UiTokens.TOOL_ROW_DP));
        card.setPadding(dp(4),dp(4),dp(2),dp(4));
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0,dp(1),0,dp(1));card.setLayoutParams(lp);
        boolean fail=m.content.startsWith("错误")||m.content.startsWith("已拒绝");
        LinearLayout head=row();
        ToolIconView iv=new ToolIconView(this,"spark",dark,fail?danger:accent);
        iv.setLayoutParams(new LinearLayout.LayoutParams(dp(20),dp(20)));
        head.addView(iv);
        TextView lb=tv(AiCore.toolLabel(m.toolName),12,text,true);
        lb.setSingleLine(true);lb.setPadding(dp(7),0,0,0);
        lb.setLayoutParams(new LinearLayout.LayoutParams(0,
            ViewGroup.LayoutParams.WRAP_CONTENT,1));
        head.addView(lb);
        TextView st=tv(fail?"失败":"成功",11.5f,
            fail?(danger):(success),true);
        head.addView(st);
        ToolIconView chev=new ToolIconView(this,"chevron",dark,muted);
        chev.setLayoutParams(new LinearLayout.LayoutParams(dp(UiTokens.CHEVRON_DP),dp(UiTokens.CHEVRON_DP)));
        head.addView(chev);
        card.addView(head);
        card.setOnClickListener(v->showToolDetail(m));
        return card;
    }
    // v2.7 markdown renderer (streaming-safe, incremental tail replace)
    android.text.SpannableStringBuilder mdInline(String s,float sp){
        android.text.SpannableStringBuilder b=
            new android.text.SpannableStringBuilder();
        for(Md.Span spn:Md.inline(s)){
            int st=b.length();b.append(spn.text);int en=b.length();
            if(spn.kind.equals("bold"))b.setSpan(
                new android.text.style.StyleSpan(Typeface.BOLD),st,en,33);
            else if(spn.kind.equals("italic"))b.setSpan(
                new android.text.style.StyleSpan(Typeface.ITALIC),st,en,33);
            else if(spn.kind.equals("strike"))b.setSpan(
                new android.text.style.StrikethroughSpan(),st,en,33);
            else if(spn.kind.equals("code")){
                b.setSpan(new android.text.style.TypefaceSpan("monospace"),st,en,33);
                b.setSpan(new android.text.style.BackgroundColorSpan(
                    dark?0xFF243145:0xFFEAF2FE),st,en,33);
                b.setSpan(new android.text.style.ForegroundColorSpan(
                    dark?0xFFA8CCFF:0xFF1756C4),st,en,33);
            }else if(spn.kind.equals("link")){
                final String url=spn.link;
                b.setSpan(new android.text.style.ClickableSpan(){
                    public void onClick(View v){
                        try{startActivity(new Intent(Intent.ACTION_VIEW,
                            Uri.parse(url.startsWith("http")?url:"https://"+url)));}
                        catch(Exception e){}}
                    public void updateDrawState(android.text.TextPaint ds){
                        ds.setColor(accent);ds.setUnderlineText(true);}
                },st,en,33);
            }
        }
        return b;
    }
    TextView mdText(String s,float sp,int color,boolean bold){
        TextView t=tv("",sp,color,bold);
        t.setText(mdInline(s,sp));
        t.setLineSpacing(0,UiTokens.AI_LINE);t.setTextIsSelectable(true);
        t.setMovementMethod(android.text.method.LinkMovementMethod.getInstance());
        return t;
    }
    View mdBlockView(Md.Block b){
        if(b.type.equals("h")){
            float[] sizes={0,17,16,15,14.5f,14,13.5f};
            TextView t=mdText(b.text,sizes[Math.min(6,b.level)],text,true);
            t.setPadding(0,dp(b.level<=2?8:6),0,dp(2));
            return t;
        }
        if(b.type.equals("hr")){
            View v=divider();
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,dp(1));
            lp.setMargins(0,dp(10),0,dp(10));v.setLayoutParams(lp);return v;
        }
        if(b.type.equals("quote")){
            LinearLayout r=row();r.setGravity(Gravity.TOP);
            View bar=new View(this);bar.setBackgroundColor(accent);
            bar.setLayoutParams(new LinearLayout.LayoutParams(dp(3),
                ViewGroup.LayoutParams.MATCH_PARENT));
            r.addView(bar);
            TextView t=mdText(b.text,13.5f,muted,false);
            t.setPadding(dp(10),dp(2),0,dp(2));
            t.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT,1));
            r.addView(t);
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0,dp(4),0,dp(4));r.setLayoutParams(lp);
            return r;
        }
        if(b.type.equals("list")){
            LinearLayout box=col();
            int[] counters=new int[4];
            for(int i=0;i<b.items.size();i++){
                int d=b.depths.get(i);
                LinearLayout r=row();r.setGravity(Gravity.TOP);
                r.setPadding(dp(4+d*16),dp(1),0,dp(1));
                String mark=b.ordered.get(i)?(++counters[d])+". ":"• ";
                TextView mk=tv(mark,14,muted,false);
                mk.setMinimumWidth(dp(20));r.addView(mk);
                TextView t=mdText(b.items.get(i),UiTokens.AI_BODY_SP,text,false);
                t.setLayoutParams(new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT,1));
                r.addView(t);box.addView(r);
            }
            box.setPadding(0,dp(2),0,dp(2));
            return box;
        }
        if(b.type.equals("table"))return mdTableView(b);
        if(b.type.equals("code"))return mdCodeView(b);
        TextView t=mdText(b.text,UiTokens.AI_BODY_SP,text,false);
        t.setPadding(0,dp(1),0,dp(1));
        return t;
    }
    View mdTableView(Md.Block b){
        LinearLayout table=col();
        table.setBackground(round(surface,10,border));
        int cols=b.header.size();
        // column widths from content, capped; wide table h-scrolls
        int[] widths=new int[cols];
        for(int c=0;c<cols;c++){
            int max=b.header.get(c).length();
            for(ArrayList<String> r:b.rows)max=Math.max(max,r.get(c).length());
            widths[c]=dp(Math.max(64,Math.min(168,28+max*7)));
        }
        for(int ri=-1;ri<b.rows.size();ri++){
            LinearLayout r=row();r.setGravity(Gravity.TOP);
            boolean head=ri<0;
            if(head)r.setBackgroundColor(accentSoft);
            else if(ri%2==1)r.setBackgroundColor(dark?0xFF141B26:0xFFF4F6F9);
            for(int c=0;c<cols;c++){
                String cell=head?b.header.get(c):b.rows.get(ri).get(c);
                TextView t=mdText(cell,12.5f,text,head);
                t.setLineSpacing(0,1.4f);
                int al=c<b.aligns.size()?b.aligns.get(c):-1;
                t.setGravity(al==0?Gravity.CENTER
                    :al==1?Gravity.END:Gravity.START);
                t.setPadding(dp(7),dp(5),dp(7),dp(5));
                t.setBackground(round(0,0,border));
                t.setLayoutParams(new LinearLayout.LayoutParams(widths[c],
                    ViewGroup.LayoutParams.WRAP_CONTENT));
                r.addView(t);
            }
            table.addView(r);
        }
        HorizontalScrollView hs=hScroll(table);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0,dp(6),0,dp(6));hs.setLayoutParams(lp);
        return hs;
    }
    View mdCodeView(Md.Block b){
        boolean codeDark=true; // code card dark in both themes (YuPy)
        LinearLayout cb=col();
        cb.setBackground(round(dark?0xFF0D131C:0xFF1E2732,12,0));
        cb.setPadding(dp(10),dp(6),dp(10),dp(6));
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0,dp(6),0,dp(6));cb.setLayoutParams(lp);
        LinearLayout head=row();
        TextView lang=tv(b.lang.length()>0?b.lang:"code",11,0xFF8FA3B8,true);
        lang.setLayoutParams(new LinearLayout.LayoutParams(0,
            ViewGroup.LayoutParams.WRAP_CONTENT,1));
        head.addView(lang);
        final String code=b.text;
        TextView copy=tv("复制",11.5f,0xFF9FC3EC,false);
        copy.setPadding(dp(10),dp(4),dp(4),dp(4));
        copy.setOnClickListener(v->{
            ClipboardManager cm=(ClipboardManager)getSystemService(CLIPBOARD_SERVICE);
            cm.setPrimaryClip(ClipData.newPlainText("YuTracer 命令",code));
            copy.setText("已复制");});
        head.addView(copy);
        TextView apply=tv("应用到设备",11.5f,0xFF9FC3EC,true);
        apply.setPadding(dp(10),dp(4),dp(2),dp(4));
        apply.setOnClickListener(v->applyCommandsSheet(code));
        head.addView(apply);
        cb.addView(head);
        // syntax highlight spans
        android.text.SpannableStringBuilder sb=
            new android.text.SpannableStringBuilder();
        for(Md.Span spn:Md.highlight(code)){
            int st=sb.length();sb.append(spn.text);int en=sb.length();
            int col=0;
            if(spn.kind.equals("kw"))col=0xFF7CC4FF;
            else if(spn.kind.equals("ip"))col=0xFFFFC46B;
            else if(spn.kind.equals("iface"))col=0xFF6EE7B7;
            else if(spn.kind.equals("num"))col=0xFFF2A3C0;
            else if(spn.kind.equals("str"))col=0xFFA8E063;
            else if(spn.kind.equals("comment"))col=0xFF8FA3B8;
            if(col!=0)sb.setSpan(
                new android.text.style.ForegroundColorSpan(col),st,en,33);
            if(spn.kind.equals("kw"))sb.setSpan(
                new android.text.style.StyleSpan(Typeface.BOLD),st,en,33);
        }
        TextView cv=tv("",12,0xFFE8EEF5,false);
        cv.setText(sb);cv.setTypeface(Typeface.MONOSPACE);
        cv.setLineSpacing(0,1.4f);cv.setTextIsSelectable(true);
        cv.setHorizontallyScrolling(true);
        HorizontalScrollView hs=hScroll(cv);
        hs.setPadding(0,dp(4),0,dp(2));
        cb.addView(hs);
        return cb;
    }
    // incremental: reuse unchanged leading block views, replace tail
    ArrayList<Md.Block> aiLiveBlocks=new ArrayList<Md.Block>();
    void renderMdInto(LinearLayout box,String md,boolean live){
        ArrayList<Md.Block> blocks=live?Md.parse(md):Md.parseCached(md);
        int keep=live?Md.stablePrefix(aiLiveBlocks,blocks):0;
        if(!live)box.removeAllViews();
        else while(box.getChildCount()>keep)
            box.removeViewAt(box.getChildCount()-1);
        for(int i=keep;i<blocks.size();i++)box.addView(mdBlockView(blocks.get(i)));
        if(live)aiLiveBlocks=blocks;
    }
    void addMarkdown(LinearLayout box,String md){renderMdInto(box,md,false);}
    void applyCommandsSheet(String cmds){
        ArrayList<Device> devs=new ArrayList<Device>();
        for(Device d:project.devices)if(!d.isEnd())devs.add(d);
        if(devs.isEmpty()){infoDialog("应用到设备","当前拓扑没有路由器/交换机。");return;}
        String[] labels=new String[devs.size()];
        Runnable[] acts=new Runnable[devs.size()];
        for(int i=0;i<devs.size();i++){
            final Device d=devs.get(i);labels[i]=d.name;
            acts[i]=()->confirmDialog("应用到 "+d.name,
                "将执行以下命令：\n\n"+cmds,()->{
                    Map<String,Object> a=new LinkedHashMap<String,Object>();
                    a.put("device",d.name);a.put("commands",cmds);
                    String r=new AiTools(project,curLabTitle,null).execute("run_cli",a);
                    touch();infoDialog("执行结果 · "+d.name,r);});
        }
        menuDialog("选择设备",labels,acts);
    }

    // ---------- AI send loop with function calling ----------
    void sendAi(String text){
        if(aiBusy)return;
        AiCore.Provider cp=currentProvider();
        if(cp==null||cp.baseUrl.trim().length()==0){
            infoDialog("还没配置 AI 供应商",
                "先添加一个 OpenAI 兼容供应商（地址、密钥、模型），再回来对话。");
            return;
        }
        if(cp.model.trim().length()==0){
            infoDialog("还没选择模型","到供应商页拉取并选择一个模型。");
            return;
        }
        AiCore.Session s=curSession();
        // bubble shows ONLY what user typed (+quote); injection/attach/web
        // go to hidden inject field, sent system-side on the wire only
        String shown=text;
        StringBuilder hidden=new StringBuilder();
        if(aiQuote.length()>0){hidden.append("引用：「").append(aiQuote).append("」");aiQuote="";}
        if(aiAttach.length()>0){if(hidden.length()>0)hidden.append("\n");
            hidden.append("[附件：").append(aiAttach).append("]");
            if(aiAttachText.length()>0)hidden.append("\n附件内容：\n").append(aiAttachText);
            aiAttach="";aiAttachUri="";aiAttachText="";}
        String inj=AiExt.injection(aiExts,text);
        if(inj.length()>0)hidden.append(inj);
        if(aiWeb)hidden.append("\n[联网搜索已开启：需要外部资料时调用 web_search 工具，并优先用本地工具验证拓扑事实]");
        AiCore.Msg um=new AiCore.Msg("user",shown);
        um.inject=hidden.toString();
        AiCore.addMsg(s,um);aiCanContinue="";
        if(!s.pinned&&(s.title.equals("新对话")||s.title.equals("新会话")||s.title.length()==0))
            s.title=AiExt.autoTitle(text);
        saveAiState();aiBusy=true;aiStop=false;
        if(page.equals("ai"))showAiChat("");
        final AiCore.Provider prov=cp;
        new Thread(()->aiLoop(prov,s)).start();
    }
    void continueAi(){
        if(aiBusy)return;
        AiCore.Provider cp=currentProvider();
        if(cp==null||cp.model.trim().length()==0){
            infoDialog("还没配置 AI 供应商","先配置供应商和模型再继续。");return;}
        aiCanContinue="";
        AiCore.Session s=curSession();
        AiCore.Msg um=new AiCore.Msg("user",
            "继续完成刚才中断的任务。不要重复已完成的步骤，先用工具确认当前拓扑与配置状态，再接着做完并验证。");
        AiCore.addMsg(s,um);saveAiState();
        aiBusy=true;aiStop=false;showAiChat("");
        new Thread(()->aiLoop(cp,s)).start();
    }
    void aiLoop(AiCore.Provider prov,AiCore.Session s){
        aiLoopStartAt=System.currentTimeMillis();
        boolean interrupted=false;String interruptWhy="";
        // v2.7.5: the whole run is ONE assistant message; every round's
        // thinking/text and every tool result append as segments
        AiCore.Msg turn=new AiCore.Msg("assistant","");
        turn.done=false;AiCore.addMsg(s,turn);saveAiState();refreshAiUi();
        try{
            int nudges=0;
            AiCore.LoopGuard guard=new AiCore.LoopGuard();
            // unlimited tool rounds: only stop / finished / loop-guard end it
            for(int round=0;;round++){
                if(aiStop)throw new RuntimeException("已停止");
                // v2.9.7 live segment: streamed thinking/text land
                // in the turn (and on disk) as they arrive, so an
                // unexpected exit keeps the partial reply
                AiCore.Seg liveSeg=AiCore.assistantSeg("","",0,"");
                AiCore.addSeg(turn,liveSeg);aiLiveSeg=liveSeg;
                saveAiChat();
                AiCore.StreamState st=null;int action=AiCore.A_INTERRUPT;
                // one round, unlimited auto-retry (backoff) on empty/
                // truncated/error streams until success or user stop;
                // partial content/tool-calls are discarded, never executed
                for(int attempt=0;;attempt++){
                    if(aiStop)throw new RuntimeException("已停止");
                    aiThinkStartAt=System.currentTimeMillis();
                    aiStreamStartAt=aiThinkStartAt;aiStreamChars=0;
                    aiStatus=(attempt>0?"连接中断，自动重试（第 "+attempt+" 次）"
                        :"思考中")+" · 第 "+(round+1)+" 轮";
                    runOnUiThread(()->{if(page.equals("ai"))renderAiMsgs();});
                    ArrayList<AiCore.Msg> hist=aiKeep<=0?AiCore.snapshot(s)
                        :AiExt.compress(AiCore.snapshot(s),aiKeep);
                    String body=AiCore.buildRequest(prov,systemPrompt(),hist,
                        mergeToolsJson(),AiExt.thinkingEffort(aiThinking));
                    st=new AiCore.StreamState();
                    liveSeg.content="";liveSeg.thinking="";liveSeg.thinkMs=0;
                    try{
                        httpStream(AiCore.chatUrl(prov),prov.apiKey,body,st);
                    }catch(Exception e){
                        if(aiStop)throw new RuntimeException("已停止");
                        st.error=e.getMessage()==null?e.toString():e.getMessage();
                    }
                    int v=AiCore.verdict(st);
                    action=AiCore.nextAction(v);
                    if(action!=AiCore.A_RETRY)break;
                    // retry discards the partial attempt on disk too
                    liveSeg.content="";liveSeg.thinking="";saveAiChat();
                    long wait=AiCore.backoffMs(attempt);
                    aiStatus="回复中断，"+(wait/1000)+" 秒后自动续接（不限次数）…";
                    refreshAiUi();
                    // chunked sleep so the stop button reacts immediately
                    for(long slept=0;slept<wait;slept+=100){
                        if(aiStop)throw new RuntimeException("已停止");
                        Thread.sleep(Math.min(100L,wait-slept));}
                }
                ArrayList<AiCore.ToolCall> calls=new ArrayList<AiCore.ToolCall>();
                for(AiCore.ToolCall c:st.calls.values())
                    if(c.name.length()>0)calls.add(c);
                long tms=st.thinking.length()==0?0
                    :(st.thinkMs()>0?st.thinkMs()
                        :System.currentTimeMillis()-aiThinkStartAt);
                turn.tokSteps++;aiLiveSteps=turn.tokSteps;
                turn.tokGenMs+=Math.max(1,
                    System.currentTimeMillis()-aiStreamStartAt);
                if(AiCore.hasUsage(st)){
                    turn.tokIn+=st.promptTokens;
                    turn.tokOut+=st.completionTokens;
                    // context/cached: LAST round's usage口径
                    turn.tokCtx=AiCore.ctxOf(st);
                    turn.tokCached=st.cachedTokens;}
                else{
                    int estIn=AiExt.estTokens(systemPrompt());
                    for(AiCore.Msg hm:AiCore.snapshot(s)){
                        estIn+=AiExt.estTokens(hm.content)
                            +AiExt.estTokens(hm.inject);
                        for(AiCore.Seg g:AiCore.segsSnapshot(hm))
                            if(g.kind.equals("tool"))
                                estIn+=AiExt.estTokens(g.content);}
                    turn.tokIn+=estIn;
                    int estOut=AiExt.estTokens(st.content.toString())
                        +AiExt.estTokens(st.thinking.toString());
                    for(AiCore.ToolCall c:calls)
                        estOut+=AiExt.estTokens(c.name)+AiExt.estTokens(c.args);
                    turn.tokOut+=estOut;turn.tokEst=true;}
                aiUsageCache=null;
                liveSeg.content=st.content.toString();
                liveSeg.thinking=st.thinking.toString();
                liveSeg.thinkMs=tms;
                liveSeg.toolCallsJson=action==AiCore.A_TOOLS
                    ?AiCore.toolCallsJson(calls):"";
                aiLiveSeg=null;
                saveAiState();refreshAiUi();
                if(action==AiCore.A_FINISH)break;
                if(action==AiCore.A_NUDGE){ // finish=length: auto-continue
                    nudges++;
                    AiCore.addSeg(turn,new AiCore.Seg("nudge",
                        "继续刚才没说完/没做完的部分，不要重复已完成内容。"));
                    saveAiState();continue;
                }
                // A_TOOLS: identical-call guard pauses instead of spinning
                if(guard.observe(AiCore.toolSignature(calls))){
                    for(AiCore.ToolCall c:calls){
                        AiCore.addSeg(turn,AiCore.toolSeg(
                            c.id.length()>0?c.id:"call_0",c.name,c.args,
                            "已暂停：连续 "+AiCore.LoopGuard.PAUSE_AT
                            +" 轮完全相同的工具调用，等待用户确认后继续。"));}
                    saveAiState();refreshAiUi();
                    interrupted=true;
                    interruptWhy="检测到连续 "+AiCore.LoopGuard.PAUSE_AT
                        +" 轮完全相同的工具调用，已暂停避免空转";
                    break;
                }
                for(AiCore.ToolCall c:calls){
                    if(aiStop)throw new RuntimeException("已停止");
                    turn.tokSteps++;aiLiveSteps=turn.tokSteps;
                    aiStatus="执行工具「"+AiCore.toolLabel(c.name)+"」· 第 "+(round+1)+" 轮";
                    refreshAiUi();
                    String result=executeAiTool(c);
                    AiCore.addSeg(turn,AiCore.toolSeg(
                        c.id.length()>0?c.id:"call_0",c.name,c.args,result));
                    saveAiState();refreshAiUi();
                }
            }
        }catch(Exception e){
            String msg=e.getMessage()==null?e.toString():e.getMessage();
            interrupted=true;
            interruptWhy=msg.equals("已停止")?"你停止了生成":msg;
        }
        aiLiveSeg=null;
        if(interrupted){
            aiCanContinue=s.id;
            AiCore.repairDanglingToolCalls(s);
            AiCore.addSeg(turn,AiCore.assistantSeg(
                "任务中断（"+interruptWhy+"）。已完成的操作都保留着，点下方「继续」可接着做完。",
                "",0,""));
        }else aiCanContinue="";
        turn.done=true;turn.content=AiCore.turnText(turn);saveAiState();
        aiBusy=false;aiConn=null;aiStatus="";
        if(aiNotifyDone)notifyReplyDone(s);
        runOnUiThread(()->{
            // a tool may have taken us to another page
            // for audit/screenshot; turn done => auto-return to AI
            // dialogue, restoring draft (bindDraft) + scroll pos.
            if(aiToolNavAway){aiToolNavAway=false;aiNav.finish();
                exitToolPage();showAiChat("");
                if(aiScroll!=null)aiScroll.post(()->{
                    renderAiMsgs();
                    aiScroll.post(()->aiScroll.scrollTo(0,aiSavedScrollY));});}
            else if(page.equals("ai"))showAiChat("");});
    }
    void refreshAiUi(){
        runOnUiThread(()->{try{if(page.equals("ai"))renderAiMsgs();}
            catch(Exception e){/* render guard: never crash chat */}});
    }
    String mergeToolsJson(){
        String base=AiCore.toolsJson(aiToolOff);
        StringBuilder ext=new StringBuilder();
        for(String[] srv:aiExtServers){
            if(srv[2]==null||srv[2].length()<3)continue;
            // stored as JSON array of tool defs already prefixed ext_
            String inner=srv[2].trim();
            if(inner.startsWith("["))inner=inner.substring(1);
            if(inner.endsWith("]"))inner=inner.substring(0,inner.length()-1);
            if(inner.trim().length()>0){
                if(ext.length()>0)ext.append(",");
                ext.append(inner);}
        }
        if(ext.length()==0)return base;
        return base.substring(0,base.length()-1)+","+ext+"]";
    }
    // YuPy parity: regenerate / edit&resend / message sheet / web search
    void regenerateFrom(AiCore.Msg m){
        if(aiBusy)return;
        AiCore.Session s=curSession();
        synchronized(s.msgs){
            int i=s.msgs.indexOf(m);if(i<0)return;
            // drop this assistant msg and everything after, keep user turn
            while(s.msgs.size()>i)s.msgs.remove(s.msgs.size()-1);
        }
        saveAiState();aiBusy=true;aiStop=false;showAiChat("");
        AiCore.Provider cp=currentProvider();
        if(cp==null){aiBusy=false;return;}
        new Thread(()->aiLoop(cp,s)).start();
    }
    void editResend(AiCore.Msg m){
        inputDialog("编辑并重发","消息内容",AiCore.displayContent(m),n->{
            if(n.trim().length()==0||aiBusy)return;
            AiCore.Session s=curSession();
            synchronized(s.msgs){
                int i=s.msgs.indexOf(m);if(i<0)return;
                while(s.msgs.size()>i)s.msgs.remove(s.msgs.size()-1);
            }
            saveAiState();sendAi(n.trim());
        });
    }
    void msgSheet(AiCore.Msg m){
        boolean user=m.role.equals("user");
        java.util.ArrayList<String[]> mi=new java.util.ArrayList<String[]>();
        java.util.ArrayList<Runnable> ma=new java.util.ArrayList<Runnable>();
        mi.add(new String[]{"copy","复制",""});
        ma.add(()->{ClipboardManager cm=(ClipboardManager)
            getSystemService(CLIPBOARD_SERVICE);
            cm.setPrimaryClip(ClipData.newPlainText("消息",
                user?AiCore.displayContent(m):AiCore.turnText(m)));});
        if(user){
            mi.add(new String[]{"edit","编辑并重发",""});
            ma.add(()->editResend(m));
        }else{
            mi.add(new String[]{"refresh","重新生成",""});
            ma.add(()->regenerateFrom(m));
            mi.add(new String[]{"star",m.starred?"取消收藏":"收藏",""});
            ma.add(()->{m.starred=!m.starred;saveAiState();renderAiMsgs();});
            mi.add(new String[]{"comment","引用回复",""});
            ma.add(()->{String qt=AiCore.turnText(m);
                aiQuote=qt.length()>60?qt.substring(0,60)+"…":qt;showAiChat("");});
        }
        mi.add(new String[]{"layers","从这里分支",""});
        ma.add(()->forkFrom(m));
        if(!user){
            mi.add(new String[]{"comment","翻译",""});
            ma.add(()->sendAi("把下面这段回复翻译成中文，只输出译文：\n"+AiCore.turnText(m)));
            mi.add(new String[]{"spark","朗读",""});
            ma.add(()->speakAi(AiCore.turnText(m)));
        }
        if(user){
            mi.add(new String[]{"star",m.starred?"取消收藏":"收藏",""});
            ma.add(()->{m.starred=!m.starred;saveAiState();renderAiMsgs();});
        }
        mi.add(new String[]{"trash","删除此条","","danger"});
        ma.add(()->{AiCore.Session s=curSession();
            synchronized(s.msgs){s.msgs.remove(m);}
            saveAiState();renderAiMsgs();});
        yuMenu(null,user?"我的消息":"AI 回复",
            mi.toArray(new String[0][]),ma.toArray(new Runnable[0]));
    }
    String webSearch(String q){
        if(q==null||q.trim().length()==0)return "错误：搜索词为空";
        String[] order=aiWebProvider.equals("duck")
            ?new String[]{"duck","bing","sogou"}
            :aiWebProvider.equals("sogou")
            ?new String[]{"sogou","bing","duck"}
            :new String[]{"bing","duck","sogou"};
        String lastErr="";
        for(String prov:order){
            String res=webSearchOne(prov,q.trim());
            if(!res.startsWith("错误"))return res;
            lastErr=res;}
        return lastErr.length()>0?lastErr:"错误：联网搜索失败";
    }
    String webSearchOne(String prov,String q){
        try{
            String enc=java.net.URLEncoder.encode(q,"UTF-8");
            String url=prov.equals("duck")
                ?"https://html.duckduckgo.com/html/?q="+enc
                :prov.equals("sogou")
                ?"https://www.sogou.com/web?query="+enc
                :"https://cn.bing.com/search?q="+enc+"&count=5";
            HttpURLConnection c=(HttpURLConnection)new URL(url).openConnection();
            c.setConnectTimeout(15000);c.setReadTimeout(20000);
            c.setRequestProperty("User-Agent","Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36");
            String html=readAll(c.getInputStream());
            return AiExt.parseBing(html,q.trim());
        }catch(Exception e){
            return "错误：联网搜索失败 "+(e.getMessage()==null?e:e.getMessage());
        }
    }
    String executeAiTool(AiCore.ToolCall c){
        if(aiToolOff.contains(c.name))
            return "错误：工具 "+c.name+" 已被用户在工具列表中关闭";
        String cat=AiCore.category(c.name);
        String eff=effPerm(cat);
        if(!cat.equals("read")){
            if(eff.equals("readonly"))
                return "已拒绝：当前权限为只读，不能执行「"
                    +AiCore.toolLabel(c.name)+"」。请向用户说明，并给出手动操作步骤。";
            if(eff.equals("ask")&&!aiAlways.contains(cat)){
                int choice=askPermission(c,cat);
                if(choice==0)return "已拒绝：用户拒绝了「"
                    +AiCore.toolLabel(c.name)+"」。停止该操作，向用户说明。";
                if(choice==2){aiAlways.add(cat);saveAiState();}
            }
        }
        Map<String,Object> args=AiCore.parseArgs(c.args);
        if(args==null)return "错误：工具参数 JSON 损坏，已拒绝执行「"
            +AiCore.toolLabel(c.name)+"」。请修正参数后重试。";
        if(c.name.equals("web_search"))return webSearch(AiCore.arg(args,"query"));
        if(c.name.startsWith("ext_"))return callExtTool(c.name,args);
        if(!cat.equals("read")){undoJson=Json.projectToJson(project);
            undoLabel="AI 修改";}
        AiTools tools=new AiTools(project,curLabTitle,
            ()->{saveProjectToFile();return "已保存项目「"+project.name+"」。";});
        tools.host=(name,a)->aiHostOp(name,a);
        String r=tools.execute(c.name,args);
        if(c.name.startsWith("snapshot_"))saveAiSnapshots();
        logTool(c.name,c.args,!r.startsWith("错误")&&!r.startsWith("已拒绝"));saveAiState();
        if(!cat.equals("read"))runOnUiThread(()->{
            touch();
            if(page.equals("canvas")){refreshSelPanel();refreshHint();}
        });
        return r;
    }
    // permission sheet on UI thread, worker waits: 0拒绝 1本此 2总是
    int askPermission(AiCore.ToolCall c,String cat){
        final CountDownLatch latch=new CountDownLatch(1);
        final int[] choice={0};
        runOnUiThread(()->{
            LinearLayout box=sheetBox("AI 请求"+AiCore.categoryLabel(cat));
            box.addView(sheetMsg(AiCore.toolLabel(c.name)
                +(c.args.length()>2?"\n"+c.args:"")));
            Button once=sheetPrimary("本此允许");
            Button always=sheetSecondary("总是允许（"+AiCore.categoryLabel(cat)+"）");
            Button deny=sheetSecondary("拒绝");
            box.addView(sheetBtnRow(deny,always,once));
            AlertDialog dlg=showSheet(box);
            once.setOnClickListener(v->{choice[0]=1;dlg.dismiss();latch.countDown();});
            always.setOnClickListener(v->{choice[0]=2;dlg.dismiss();latch.countDown();});
            deny.setOnClickListener(v->{choice[0]=0;dlg.dismiss();latch.countDown();});
            dlg.setOnDismissListener(d->latch.countDown());
        });
        try{latch.await(120,TimeUnit.SECONDS);}catch(Exception e){}
        return choice[0];
    }
    String aiHostOp(String name,Map<String,Object> a){
        final String[] out={""};
        final CountDownLatch latch=new CountDownLatch(1);
        runOnUiThread(()->{
            // page navigation really navigates (audit/screenshot on
            // target page); AI loop keeps running in background and
            // auto-returns to the dialogue when the turn ends.
            boolean nav=false;
            toolNavGuard=!nav;
            try{out[0]=aiHostOpUi(name,a);}
            catch(Exception e){out[0]="错误："+e.getMessage();}
            finally{toolNavGuard=false;}
            latch.countDown();});
        boolean done=false;
        try{done=latch.await(30,TimeUnit.SECONDS);}catch(Exception e){}
        if(!done)return "错误：宿主工具执行超时（30s），结果未知，未假报成功";
        return out[0];
    }
    String aiHostOpUi(String name,Map<String,Object> a){
        if(name.equals("select_device")){
            Device d=project.devByName(AiCore.arg(a,"device"));
            if(d==null)return "错误：找不到设备「"+AiCore.arg(a,"device")+"」";
            if(canvas!=null)canvas.selDev=d.id; // background, no page switch
            return "已在后台选中 "+d.name+"（"+d.model()+"，位置 ("
                +(int)d.x+","+(int)d.y+")）。";}
        if(name.equals("open_device_page")){
            Device d=project.devByName(AiCore.arg(a,"device"));
            if(d==null)return "错误：找不到设备「"+AiCore.arg(a,"device")+"」";
            return "错误：未打开设备页（工具执行期间禁止跳页，以免中断 AI 对话）："
                +d.name+"（"+d.model()+"）配置请用 get_device_config 读取，"
                +"不要重试 open_device_page。";}
        if(name.equals("fit_view")){
            if(canvas==null)return "错误：当前不在画布页，无法适配视图";
            fitCanvas();
            return "已适配画布视图。";}
        if(name.equals("send_pdu")){
            Device src=project.devByName(AiCore.arg(a,"src"));
            if(src==null&&Ip.valid(AiCore.arg(a,"src")))
                src=new Engine(project).deviceByIp(AiCore.arg(a,"src"));
            Device dst=project.devByName(AiCore.arg(a,"dst"));
            if(dst==null&&Ip.valid(AiCore.arg(a,"dst")))
                dst=new Engine(project).deviceByIp(AiCore.arg(a,"dst"));
            if(src==null||dst==null)return "错误：找不到源/目标设备（可用设备名或已配置的 IP 地址）";
            String proto=AiCore.arg(a,"proto").toUpperCase();
            if(proto.length()==0)proto="ICMP";
            if(!proto.equals("ICMP")&&!proto.equals("TCP")&&!proto.equals("UDP"))
                return "错误：proto 必须是 ICMP/TCP/UDP，收到「"+proto+"」";
            int port=0;
            if(a.get("port")!=null){
                try{port=(int)Double.parseDouble(String.valueOf(a.get("port")));}
                catch(Exception e){return "错误：port 必须是 0-65535 的数字";}
                if(port<0||port>65535)return "错误：port 必须是 0-65535 的数字";}
            if(!proto.equals("ICMP")&&port==0)
                return "错误：TCP/UDP PDU 必须给出 port";
            PduRecord rec=new PduRecord(project.nextId++);
            rec.src=src.name;rec.dst=dst.name;rec.proto=proto;rec.port=port;
            rec.complex=!proto.equals("ICMP");
            project.pdus.add(rec);
            SimResult sr=new Engine(project).complexPdu(src,dst,proto,port);
            firePdu(src,dst,proto,port);
            touch();
            if(!sr.ok)return "错误：PDU 未到达："+sr.reason
                +"（已记录并在后台模拟，可用 sim_step 看断点）";
            return "已发送 "+proto+" PDU "+src.name+" -> "+dst.name
                +"，结果："+sr.reason+"，可用 sim_step 单步。";}
        if(name.equals("sim_step")){
            if(simSteps.isEmpty())return "错误：还没有模拟，先 send_pdu";
            if(simIdx>=simSteps.size()-1)
                return "错误：已在模拟最后一步（"+simSteps.size()+"/"
                    +simSteps.size()+"），先 send_pdu 重新发送";
            simIdx++;
            refreshSimPanel();
            return "模拟第 "+(simIdx+1)+"/"+simSteps.size()+" 步："
                +simSteps.get(Math.min(simIdx,simSteps.size()-1));}
        if(name.equals("open_lab")||name.equals("reset_lab")){
            String q=name.equals("reset_lab")?curLabTitle:AiCore.arg(a,"lab");
            if(q==null||q.trim().length()==0)
                return "错误："+(name.equals("reset_lab")
                    ?"当前没有打开的实验，无可重置":"lab 参数为空，请给出实验名");
            Lab lab=null;
            for(Lab l:Labs.allLabs())
                if(l.title.equals(q)||l.id.equals(q)||l.title.contains(q)){lab=l;break;}
            if(lab==null)return "错误：找不到实验「"+q+"」";
            openLab(lab);
            return "已"+(name.equals("reset_lab")?"重置":"打开")+"实验「"+lab.title
                +"」拓扑（后台加载，不跳页，当前对话不中断）。目标："+AiCore.join(Labs.objectives(lab),"；");}
        if(name.equals("list_projects")){
            ArrayList<File> fs=projectFiles();
            if(fs.isEmpty())return "暂无保存的项目。";
            StringBuilder b=new StringBuilder("我的项目：\n");
            for(File f:fs)b.append("- ").append(f.getName().replace(".json",""))
                .append("（").append(relTime(f.lastModified())).append("）\n");
            return b.toString().trim();}
        if(name.equals("open_project")){
            String n=AiCore.arg(a,"name");
            for(File f:projectFiles())
                if(f.getName().equals(n+".json")||f.getName().equals(n)){
                    openProjectFile(f);
                    return "已打开项目「"+project.name+"」（后台加载，不跳页）。\n"
                        +AiCore.topologySummary(project);}
            return "错误：找不到项目「"+n+"」，先 list_projects";}
        if(name.equals("save_project_as")){
            String n=AiCore.arg(a,"name");
            if(n.length()==0)return "错误：项目名为空";
            project.name=n;saveProjectToFile();touch();
            return "已另存为「"+n+"」。";}
        if(name.equals("export_project")){
            String fn=project.name.replaceAll("[\\\\/:*?\"<>|]","_")+"-导出.json";
            try{writeFile(new File(projectsDir(),fn),Json.projectToJson(project));
                return "已导出到我的项目文件 "+fn+"（"
                    +Json.projectToJson(project).length()+" 字符）。";}
            catch(Exception e){return "错误：导出失败 "+e.getMessage();}}
        if(name.equals("import_project")){
            String json=AiCore.arg(a,"json");
            try{Project p=Json.projectFromJson(json);
                if(p.devices.isEmpty())return "错误：JSON 里没有设备，不是有效项目";
                project=p;curLabTitle="";projectSwitchCleanup();resetCanvasState();touch();showCanvas();
                return "已导入项目「"+p.name+"」（后台加载，不跳页）。\n"+AiCore.topologySummary(p);}
            catch(Exception e){return "错误：导入失败 "+e.getMessage();}}
        if(name.equals("delete_project")){
            String n=AiCore.arg(a,"name");
            for(File f:projectFiles())
                if(f.getName().equals(n+".json")||f.getName().equals(n)){
                    if(!f.delete())return "错误：删除项目「"+n+"」失败（文件仍存在）";
                    return "已删除项目「"+n+"」。";}
            return "错误：找不到项目「"+n+"」";}
        if(name.equals("get_settings")){
            return "主题="+themeMode+" 密度="+(compact?"紧凑":"标准")
                +" 端口标签="+optPortLabels+" 设备名标签="+optNameLabels
                +" 型号标签="+optModelLabels+" 自动选端口="+optAutoPort
                +" 模拟速度="+simSpeed+" AI权限="+aiPermLabel();}
        if(name.equals("set_setting")){
            String k=AiCore.arg(a,"key"),v=AiCore.arg(a,"value");
            SharedPreferences pf=getSharedPreferences("yutracer",MODE_PRIVATE);
            if(k.equals("theme")){themeMode=v;
                pf.edit().putString("theme",v).apply();applyTheme();}
            else if(k.equals("density")){compact=v.equals("compact")||v.equals("紧凑");
                pf.edit().putBoolean("densityCompact",compact).apply();}
            else if(k.equals("port_labels")){optPortLabels=truthy(v);
                saveOption("optPortLabels",optPortLabels);}
            else if(k.equals("name_labels")){optNameLabels=truthy(v);
                saveOption("optNameLabels",optNameLabels);}
            else if(k.equals("model_labels")){optModelLabels=truthy(v);
                saveOption("optModelLabels",optModelLabels);}
            else if(k.equals("auto_port")){optAutoPort=truthy(v);
                saveOption("optAutoPort",optAutoPort);}
            else if(k.equals("sim_speed")){
                try{simSpeed=Float.parseFloat(v);}catch(Exception e){
                    return "错误：sim_speed 应为数字";}
                pf.edit().putFloat("simSpeed",simSpeed).apply();}
            else if(k.equals("permission")){
                if(v.equals("readonly")||v.equals("只读"))aiPermLevel="readonly";
                else if(v.equals("full")||v.equals("完全权限"))aiPermLevel="full";
                else aiPermLevel="ask";
                saveAiState();}
            else return "错误：未知设置项 "+k;
            return "已设置 "+k+"="+v+"。";}
        return "错误：未知宿主工具 "+name;
    }
    boolean truthy(String v){
        return v.equals("true")||v.equals("1")||v.equals("on")||v.equals("开");
    }
    void firePdu(Device src,Device dst,String proto,int port){
        simMode=true;
        if(!page.equals("canvas"))showCanvas();
        runPdu(src,dst,proto,port,!proto.equals("ICMP"));
        refreshSimPanel();applyContextSurfaces();
    }
    // ---------- HTTP (OpenAI compatible, cleartext allowed) ----------
    HttpURLConnection openConn(String url,String key)throws Exception{
        AiCore.Provider cp=currentProvider();
        HttpURLConnection c;
        if(cp!=null&&cp.proxy.trim().length()>0&&url.startsWith(
                AiCore.normalizeBase(cp.baseUrl))){
            String[] hp=cp.proxy.trim().split(":");
            java.net.Proxy px=new java.net.Proxy(java.net.Proxy.Type.HTTP,
                new java.net.InetSocketAddress(hp[0],
                    hp.length>1?Integer.parseInt(hp[1]):80));
            c=(HttpURLConnection)new URL(url).openConnection(px);
        }else c=(HttpURLConnection)new URL(url).openConnection();
        if(cp!=null&&cp.extraHeaders.trim().length()>0
                &&url.startsWith(AiCore.normalizeBase(cp.baseUrl)))
            for(String line:cp.extraHeaders.split("\n")){
                int i=line.indexOf(':');
                if(i>0)c.setRequestProperty(line.substring(0,i).trim(),
                    line.substring(i+1).trim());}
        if(cp!=null&&cp.protocol.equals("anthropic"))
            c.setRequestProperty("anthropic-version","2023-06-01");
        c.setConnectTimeout(20000);c.setReadTimeout(120000);
        c.setRequestProperty("Content-Type","application/json");
        if(key!=null&&key.trim().length()>0)
            c.setRequestProperty("Authorization","Bearer "+key.trim());
        return c;
    }
    String readAll(InputStream in)throws Exception{
        ByteArrayOutputStream b=new ByteArrayOutputStream();
        byte[] buf=new byte[8192];int n;
        while((n=in.read(buf))>0)b.write(buf,0,n);
        return new String(b.toByteArray(),"UTF-8");
    }
    void httpStream(String url,String key,String body,AiCore.StreamState st)
            throws Exception{
        HttpURLConnection c=openConn(url,key);aiConn=c;
        c.setRequestMethod("POST");c.setDoOutput(true);
        OutputStream o=c.getOutputStream();
        o.write(body.getBytes("UTF-8"));o.close();
        int code=c.getResponseCode();
        if(code>=400){
            String err="";
            try{err=readAll(c.getErrorStream());}catch(Exception e){}
            throw new RuntimeException("HTTP "+code+" "+briefErr(err));
        }
        String ctype=c.getContentType()==null?"":c.getContentType();
        if(!ctype.contains("event-stream")){
            AiCore.parseChatBody(readAll(c.getInputStream()),st);
            syncLiveSeg(st);saveAiChat();
            return;
        }
        BufferedReader br=new BufferedReader(
            new InputStreamReader(c.getInputStream(),"UTF-8"));
        String line;long lastUi=0;
        while((line=br.readLine())!=null){
            if(aiStop){c.disconnect();throw new RuntimeException("已停止");}
            int before=st.content.length()+st.thinking.length();
            String delta=AiCore.parseSseLine(line,st);
            aiStreamChars+=Math.max(0,st.content.length()
                +st.thinking.length()-before)+delta.length()*0;
            syncLiveSeg(st);saveAiChatThrottled();
            if(st.error.length()>0)break;
            if(System.currentTimeMillis()-lastUi>120){
                lastUi=System.currentTimeMillis();
                final String cur=st.content.toString();
                final String thk=st.thinking.toString();
                runOnUiThread(()->{try{
                    if(aiLiveThinkBody!=null&&thk.length()>0)
                        aiLiveThinkBody.setText(thk);
                    if(aiLiveMd!=null&&cur.length()>0){
                        renderMdInto(aiLiveMd,cur,true);
                        scrollAiBottom();}
                }catch(Exception e){}});
            }
        }
    }
    void syncLiveSeg(AiCore.StreamState st){
        AiCore.Seg g=aiLiveSeg;if(g==null)return;
        g.content=st.content.toString();
        g.thinking=st.thinking.toString();
        if(st.thinkMs()>0)g.thinkMs=st.thinkMs();}
    String briefErr(String err){
        try{
            Map<String,Object> m=Json.map(new Json.P(err).val());
            Object e=m.get("error");
            if(e instanceof Map){
                String msg=Json.str(Json.map(e),"message");
                if(msg.length()>0)return msg;}
        }catch(Exception ex){}
        return err.length()>160?err.substring(0,160):err;
    }
    String httpGet(String url,String key)throws Exception{
        HttpURLConnection c=openConn(url,key);
        c.setRequestMethod("GET");
        int code=c.getResponseCode();
        if(code>=400)throw new RuntimeException("HTTP "+code+" "
            +briefErr(readAll(c.getErrorStream())));
        return readAll(c.getInputStream());
    }
    String httpPost(String url,String key,String body)throws Exception{
        HttpURLConnection c=openConn(url,key);
        c.setRequestMethod("POST");c.setDoOutput(true);
        OutputStream o=c.getOutputStream();
        o.write(body.getBytes("UTF-8"));o.close();
        int code=c.getResponseCode();
        if(code>=400)throw new RuntimeException("HTTP "+code+" "
            +briefErr(readAll(c.getErrorStream())));
        return readAll(c.getInputStream());
    }

    // ---------- providers ----------
    // RikkaHub-style status tag: small square slight-round chip.
    TextView tagChip(String label,int fg,int bgc){
        TextView t=tv(label,11,fg,true);t.setSingleLine(true);
        t.setPadding(dp(7),dp(2),dp(7),dp(2));
        t.setBackground(round(bgc,4,0));return t;}
    String providerQuery="";
    void showAiProviders(){draftScope="page:aiproviders";
        page="aiproviders";applyTheme();
        LinearLayout root=col();root.setBackgroundColor(bg);
        root.addView(blueAppBar("AI 供应商",true,null));
        LinearLayout body=col();body.setPadding(0,dp(4),0,dp(12));
        // search row (RikkaHub provider search), icon + flat input
        LinearLayout srow=row();srow.setPadding(dp(14),dp(4),dp(14),dp(2));
        ToolIconView sic=new ToolIconView(this,"search",dark,muted);
        sic.setLayoutParams(new LinearLayout.LayoutParams(dp(22),dp(22)));
        srow.addView(sic);srow.addView(spacerW(6));
        EditText search=input("搜索供应商",providerQuery);
        search.setLayoutParams(new LinearLayout.LayoutParams(0,dp(40),1));
        srow.addView(search);body.addView(srow);
        final LinearLayout listBox=col();body.addView(listBox);
        final Runnable[] render=new Runnable[1];
        render[0]=()->{
            listBox.removeAllViews();
            String q=providerQuery.trim().toLowerCase();
            AiCore.Provider cp=currentProvider();
            int shown=0;
            LinearLayout g=card();
            for(int i=0;i<aiProviders.size();i++){
                AiCore.Provider pr=aiProviders.get(i);
                if(q.length()>0&&!pr.name.toLowerCase().contains(q)
                    &&!pr.baseUrl.toLowerCase().contains(q)
                    &&!pr.model.toLowerCase().contains(q))continue;
                shown++;
                LinearLayout r=row();r.setMinimumHeight(dp(56));
                r.setPadding(dp(2),dp(6),dp(2),dp(6));
                r.setBackground(new RippleDrawable(
                    ColorStateList.valueOf(accentSoft),null,round(0xFFFFFFFF,6,0)));
                FrameLayout tile=new FrameLayout(this);
                tile.setBackground(round(accentSoft,8,0));
                ToolIconView iv=new ToolIconView(this,"spark",dark,
                    dark?0xFFA8CCFF:0xFF1756C4);
                {FrameLayout.LayoutParams tlp4=new FrameLayout.LayoutParams(dp(26),dp(26));tlp4.gravity=Gravity.CENTER;iv.setLayoutParams(tlp4);}
                tile.addView(iv);
                r.addView(tile,new LinearLayout.LayoutParams(dp(26),dp(26)));
                LinearLayout tx=col();tx.setPadding(dp(10),0,0,0);
                boolean cur=cp!=null&&cp.id.equals(pr.id);
                TextView nm=tv(pr.name,14,pr.enabled?text:muted,true);
                nm.setSingleLine(true);nm.setEllipsize(null);
                fitLabel(nm,Math.max(120,screenDpW()-170));
                tx.addView(nm);
                LinearLayout tags=row();tags.setPadding(0,dp(3),0,0);
                tags.addView(tagChip(pr.enabled?"已启用":"已禁用",
                    pr.enabled?(dark?0xFF7ED491:0xFF1B7A3D):muted,
                    pr.enabled?(dark?0xFF17351F:0xFFDFF3E2):accentSoft));
                tags.addView(spacerW(5));
                tags.addView(tagChip(pr.models.size()+" 个模型",
                    dark?0xFFA8CCFF:0xFF1756C4,accentSoft));
                if(cur){tags.addView(spacerW(5));
                    tags.addView(tagChip("当前",onAccent,accentFill));}
                tx.addView(tags);
                TextView sub=tv((pr.baseUrl.length()>0?pr.baseUrl:"未填地址")
                    +" · "+(pr.model.length()>0?pr.model:"未选模型"),
                    11.5f,muted,false);
                sub.setSingleLine(true);sub.setEllipsize(null);
                fitLabel(sub,Math.max(120,screenDpW()-120));
                sub.setPadding(0,dp(3),0,0);tx.addView(sub);
                tx.setLayoutParams(new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT,1));
                r.addView(tx);r.addView(tv(" ›",13,muted,false));
                final AiCore.Provider fp=pr;
                r.setOnClickListener(v->showAiProviderEdit(fp));
                if(shown>1)g.addView(divider());
                g.addView(r);
            }
            if(shown==0){
                TextView e=tv(aiProviders.isEmpty()
                    ?"还没有供应商。\n点下方添加，选择预设或自定义 OpenAI 兼容接口，填密钥后拉取模型。"
                    :"没有匹配「"+providerQuery+"」的供应商。",
                    13,muted,false);
                e.setLineSpacing(0,1.5f);e.setPadding(dp(14),dp(24),dp(14),dp(8));
                listBox.addView(e);
            }else listBox.addView(g);
        };
        render[0].run();
        search.addTextChangedListener(new android.text.TextWatcher(){
            public void beforeTextChanged(CharSequence c,int a,int b,int d){}
            public void onTextChanged(CharSequence c,int a,int b,int d){
                providerQuery=c.toString();render[0].run();}
            public void afterTextChanged(android.text.Editable e){}});
        Button add=btn("添加供应商",true);
        LinearLayout.LayoutParams alp=new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,dp(40));
        alp.setMargins(dp(14),dp(8),dp(14),0);add.setLayoutParams(alp);
        add.setOnClickListener(v->showAddProviderSheet());
        body.addView(add);
        root.addView(scroll(body),new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,0,1));
        setRoot(root);
    }
    // Add-provider bottom sheet with presets (RikkaHub style):
    // nothing is saved until a preset/custom entry is tapped.
    void showAddProviderSheet(){
        LinearLayout box=sheetBox("添加供应商");
        box.addView(sheetMsg("选择预设快速填地址，或自定义任意 OpenAI 兼容接口。密钥只保存在本机。"));
        String[][] presets={
            {"OpenAI","https://api.openai.com/v1"},
            {"DeepSeek","https://api.deepseek.com/v1"},
            {"硅基流动","https://api.siliconflow.cn/v1"},
            {"OpenRouter","https://openrouter.ai/api/v1"},
            {"月之暗面","https://api.moonshot.cn/v1"},
            {"自定义",""}};
        final AlertDialog[] ref=new AlertDialog[1];
        for(String[] pre:presets){
            LinearLayout r=row();r.setMinimumHeight(dp(48));
            r.setPadding(dp(2),dp(4),dp(2),dp(4));
            r.setBackground(new RippleDrawable(
                ColorStateList.valueOf(accentSoft),null,round(0xFFFFFFFF,6,0)));
            FrameLayout tile=new FrameLayout(this);
            tile.setBackground(round(accentSoft,8,0));
            ToolIconView iv=new ToolIconView(this,
                pre[0].equals("自定义")?"edit":"spark",dark,
                dark?0xFFA8CCFF:0xFF1756C4);
            {FrameLayout.LayoutParams tlp5=new FrameLayout.LayoutParams(dp(24),dp(24));tlp5.gravity=Gravity.CENTER;iv.setLayoutParams(tlp5);}
            tile.addView(iv);
            r.addView(tile,new LinearLayout.LayoutParams(dp(24),dp(24)));
            LinearLayout tx=col();tx.setPadding(dp(10),0,0,0);
            tx.addView(tv(pre[0],14,text,true));
            if(pre[1].length()>0)tx.addView(tv(pre[1],11.5f,muted,false));
            tx.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT,1));
            r.addView(tx);r.addView(tv(" ›",13,muted,false));
            r.setOnClickListener(v->{
                if(ref[0]!=null)ref[0].dismiss();
                AiCore.Provider p=new AiCore.Provider(
                    pre[0].equals("自定义")?"新供应商":pre[0],pre[1]);
                aiProviders.add(p);saveAiState();showAiProviderEdit(p);});
            box.addView(r);box.addView(divider());
        }
        Button cancel=sheetSecondary("取消");box.addView(cancel);
        ref[0]=showSheet(box);
        cancel.setOnClickListener(v->ref[0].dismiss());
    }
    void showAiProviderEdit(AiCore.Provider p){
        draftScope="provider:"+p.id;page="aiprovider";applyTheme();
        LinearLayout root=col();root.setBackgroundColor(bg);
        root.addView(blueAppBar("供应商",true,null));
        // tabs 配置 / 模型 (tap 模型 auto-fetch, YuPy behaviour)
        LinearLayout tabs=row();tabs.setPadding(dp(14),dp(3),dp(14),dp(3));
        tabs.setBackgroundColor(surface);
        final TextView tabCfg=tv("配置",13.5f,accent,true);
        final TextView tabModel=tv("模型",13.5f,muted,false);
        final TextView tabAdv=tv("高级设置",13.5f,muted,false);
        View uCfg=new View(this),uModel=new View(this),uAdv=new View(this);
        TextView[] _tabs={tabCfg,tabModel,tabAdv};
        View[] _us={uCfg,uModel,uAdv};
        for(int ti=0;ti<3;ti++){
            LinearLayout cell=col();cell.setGravity(Gravity.CENTER);
            _tabs[ti].setGravity(Gravity.CENTER);
            _tabs[ti].setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,dp(31)));
            cell.addView(_tabs[ti]);
            _us[ti].setLayoutParams(new LinearLayout.LayoutParams(dp(28),dp(3)));
            cell.addView(_us[ti]);
            cell.setLayoutParams(new LinearLayout.LayoutParams(0,dp(34),1));
            tabs.addView(cell);}
        uCfg.setBackgroundColor(accent);
        root.addView(tabs);
        LinearLayout body=col();body.setPadding(0,dp(6),0,dp(20));
        root.addView(scroll(body),new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,0,1));
        setRoot(root);
        final Runnable[] showCfg=new Runnable[1];
        final Runnable[] showModels=new Runnable[1];
        final Runnable[] showAdv=new Runnable[1];
        showCfg[0]=()->{
            tabCfg.setTextColor(accent);uCfg.setBackgroundColor(accent);
            tabModel.setTextColor(muted);uModel.setBackgroundColor(0);
            tabAdv.setTextColor(muted);uAdv.setBackgroundColor(0);
            body.removeAllViews();
            LinearLayout g=card();
            g.addView(tv("名称",12,muted,true));
            EditText nameE=input("供应商名称",p.name);g.addView(nameE);
            g.addView(tv("接口地址（Base URL）",12,muted,true));
            EditText urlE=input("https://api.openai.com/v1",p.baseUrl);g.addView(urlE);
            g.addView(tv("API 密钥",12,muted,true));
            LinearLayout keyRow=row();
            EditText keyE=input("sk-…",p.apiKey);
            keyE.setInputType(InputType.TYPE_CLASS_TEXT
                |InputType.TYPE_TEXT_VARIATION_PASSWORD);
            keyE.setLayoutParams(new LinearLayout.LayoutParams(0,dp(40),1));
            keyRow.addView(keyE);
            final boolean[] shown={false};
            ToolIconView eye=new ToolIconView(this,"eye",dark,muted);
            eye.setLayoutParams(new LinearLayout.LayoutParams(dp(40),dp(40)));
            eye.setOnClickListener(v->{
                shown[0]=!shown[0];
                keyE.setInputType(InputType.TYPE_CLASS_TEXT|(shown[0]
                    ?InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                    :InputType.TYPE_TEXT_VARIATION_PASSWORD));
                keyE.setSelection(keyE.getText().length());});
            keyRow.addView(eye);
            ToolIconView copy=new ToolIconView(this,"copy",dark,muted);
            copy.setLayoutParams(new LinearLayout.LayoutParams(dp(40),dp(40)));
            copy.setOnClickListener(v->{
                ClipboardManager cm=(ClipboardManager)getSystemService(CLIPBOARD_SERVICE);
                cm.setPrimaryClip(ClipData.newPlainText("API 密钥",
                    keyE.getText().toString()));
                notify("密钥已复制");});
            keyRow.addView(copy);
            g.addView(keyRow);
            TextView hint=tv("密钥只保存在本机，不上传到 YuTracer 服务器。支持 http 地址。",
                11.5f,muted,false);
            hint.setLineSpacing(0,1.45f);hint.setPadding(0,dp(8),0,0);
            g.addView(hint);
            LinearLayout enRow=row();enRow.setMinimumHeight(dp(46));
            TextView enLb=tv("启用此供应商",13.5f,text,false);
            enLb.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT,1));
            enRow.addView(enLb);
            Switch enSw=styledSwitch();enSw.setMinimumHeight(dp(40));enSw.setChecked(p.enabled);
            enSw.setOnCheckedChangeListener((b,c)->{p.enabled=c;saveAiState();});
            enRow.addView(enSw);g.addView(enRow);
            g.addView(tv("上下文长度（新模型默认）",12,muted,true));
            EditText ctxE=input("1000000",
                String.valueOf(AiCore.migrateContextLength(
                    p.contextLength)));
            ctxE.setInputType(InputType.TYPE_CLASS_NUMBER);
            g.addView(ctxE);
            TextView ctxHint=tv("默认 1M（1000000）；只影响之后添加的模型，"
                +"已添加模型在各自「编辑」里改。",11.5f,muted,false);
            ctxHint.setPadding(0,dp(6),0,0);g.addView(ctxHint);
            body.addView(g);
            Button save=btn("保存并拉取模型",true);
            LinearLayout.LayoutParams slp=new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,dp((screenDpW()<350||getResources().getConfiguration().fontScale>1.15f)?54:40));
            slp.setMargins(dp(14),dp(8),dp(14),0);save.setLayoutParams(slp);
            save.setOnClickListener(v->{
                p.name=nameE.getText().toString().trim();
                if(p.name.length()==0)p.name="供应商";
                p.baseUrl=AiCore.normalizeBase(urlE.getText().toString());
                p.apiKey=keyE.getText().toString().trim();
                try{int cv=Integer.parseInt(
                        ctxE.getText().toString().trim());
                    if(cv>0)p.contextLength=cv;}catch(Exception ignore){}
                setCurrentProvider(p);saveAiState();
                fetchModels(p,()->showModels[0].run());});
            body.addView(save);
            Button test=btn("测试连接",false);
            LinearLayout.LayoutParams tlp=new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,dp((screenDpW()<350||getResources().getConfiguration().fontScale>1.15f)?54:40));
            tlp.setMargins(dp(14),dp(8),dp(14),0);test.setLayoutParams(tlp);
            test.setOnClickListener(v->{
                p.baseUrl=AiCore.normalizeBase(urlE.getText().toString());
                p.apiKey=keyE.getText().toString().trim();
                saveAiState();testProvider(p);});
            body.addView(test);
            Button delKey=btn("删除已存 Key",false);
            LinearLayout.LayoutParams dklp=new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,dp((screenDpW()<350||getResources().getConfiguration().fontScale>1.15f)?54:40));
            dklp.setMargins(dp(14),dp(8),dp(14),0);delKey.setLayoutParams(dklp);
            delKey.setOnClickListener(v->confirmDialog("删除已存 Key",
                "删除后需重新填写密钥才能聊天。",()->{
                    p.apiKey="";keyE.setText("");saveAiState();notify("已删除");}));
            body.addView(delKey);
            Button del=btn("删除供应商",false);
            LinearLayout.LayoutParams dlp=new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,dp((screenDpW()<350||getResources().getConfiguration().fontScale>1.15f)?54:40));
            dlp.setMargins(dp(14),dp(8),dp(14),0);del.setLayoutParams(dlp);
            del.setTextColor(danger);
            del.setOnClickListener(v->confirmDialog("删除供应商",
                "删除「"+p.name+"」及其密钥？",()->{
                    aiProviders.remove(p);saveAiState();showAiProviders();}));
            body.addView(del);
        };
        showModels[0]=()->{
            tabModel.setTextColor(accent);uModel.setBackgroundColor(accent);
            tabCfg.setTextColor(muted);uCfg.setBackgroundColor(0);
            tabAdv.setTextColor(muted);uAdv.setBackgroundColor(0);
            body.removeAllViews();
            LinearLayout g=card();
            if(p.models.isEmpty()){
                TextView e=tv("暂无已添加模型。\n点下方「拉取模型」勾选添加，或手动添加。",13,muted,false);
                e.setPadding(0,dp(8),0,dp(8));g.addView(e);
            }
            for(int i=0;i<p.models.size();i++){
                String m=p.models.get(i);
                LinearLayout r=row();r.setMinimumHeight(dp(46));
                r.setPadding(dp(2),dp(4),dp(2),dp(4));
                r.setBackground(new RippleDrawable(
                    ColorStateList.valueOf(accentSoft),null,round(0xFFFFFFFF,10,0)));
                LinearLayout mtx=col();
                TextView lb=tv(AiCore.modelDisplayName(p,m),13.5f,text,
                    m.equals(p.model));
                lb.setSingleLine(false);lb.setMaxLines(2);
                lb.setEllipsize(null);
                mtx.addView(lb);
                String dn=AiCore.modelDisplayName(p,m);
                mtx.addView(tv((dn.equals(m)?"":m+" · ")
                    +AiExt.capabilityTags(m)+" · "
                    +AiCore.contextLabel(AiCore.modelContextLength(p,m))
                    +(p.favModels.contains(m)?" · 已收藏":""),
                    11,muted,false));
                mtx.setLayoutParams(new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT,1));
                r.addView(mtx);
                TextView ed=tv("编辑",12,accent,false);
                ed.setGravity(Gravity.CENTER);
                ed.setMinimumHeight(dp(40));
                ed.setPadding(dp(10),dp(8),dp(4),dp(8));
                final String em=m;
                ed.setOnClickListener(v->showEditModelSheet(p,em,showModels[0]));
                r.addView(ed);
                if(m.equals(p.model)){ToolIconView tk=new ToolIconView(
                    this,"tick",dark,accent);
                    tk.setLayoutParams(new LinearLayout.LayoutParams(
                        dp(20),dp(20)));r.addView(tk);}
                final String fm=m;
                r.setOnClickListener(v->{
                    p.model=fm;setCurrentProvider(p);saveAiState();
                    showModels[0].run();});
                g.addView(r);
                if(i<p.models.size()-1)g.addView(divider());
            }
            body.addView(g);
            Button manual=btn("＋ 手动添加模型",false);
            LinearLayout.LayoutParams mlp=new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,dp((screenDpW()<350||getResources().getConfiguration().fontScale>1.15f)?54:40));
            mlp.setMargins(dp(14),dp(8),dp(14),0);manual.setLayoutParams(mlp);
            manual.setOnClickListener(v->inputDialog("手动添加模型","模型名","",n->{
                String mm=n.trim();
                if(mm.length()==0)return;
                if(p.models.contains(mm)){notify("该模型已添加");return;}
                p.models.add(mm);
                if(!p.modelCtx.containsKey(mm))
                    p.modelCtx.put(mm,AiCore.migrateContextLength(
                        p.contextLength));
                if(p.model.length()==0)p.model=mm;
                saveAiState();showModels[0].run();}));
            body.addView(manual);
            Button refresh=btn("拉取模型（勾选添加）",false);
            LinearLayout.LayoutParams rlp=new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,dp((screenDpW()<350||getResources().getConfiguration().fontScale>1.15f)?54:40));
            rlp.setMargins(dp(14),dp(8),dp(14),0);refresh.setLayoutParams(rlp);
            refresh.setOnClickListener(v->fetchModels(p,()->showModels[0].run()));
            body.addView(refresh);
        };
        showAdv[0]=()->{
            tabAdv.setTextColor(accent);uAdv.setBackgroundColor(accent);
            tabCfg.setTextColor(muted);uCfg.setBackgroundColor(0);
            tabModel.setTextColor(muted);uModel.setBackgroundColor(0);
            body.removeAllViews();
            LinearLayout g=card();
            g.addView(tv("温度 temperature（可空）",12,muted,true));
            EditText tempE=input("如 0.7",p.temperature);g.addView(tempE);
            g.addView(tv("最大输出 max_tokens（可空）",12,muted,true));
            EditText maxE=input("如 4096",p.maxTokens);g.addView(maxE);
            g.addView(tv("接口类型 protocol",12,muted,true));
            TextView protoV=tv(p.protocol+"（点选：openai/anthropic/gemini）",13.5f,text,false);
            protoV.setPadding(dp(4),dp(10),dp(4),dp(10));
            protoV.setOnClickListener(v->menuDialog("接口类型",
                new String[]{"OpenAI Chat（兼容绝大多数中转与官方接口）",
                    "Anthropic Messages（Claude 官方接口格式）",
                    "Gemini（Google Gemini 的 OpenAI 兼容接口）"},
                new Runnable[]{()->{p.protocol="openai";protoV.setText(p.protocol);},
                    ()->{p.protocol="anthropic";protoV.setText(p.protocol);},
                    ()->{p.protocol="gemini";protoV.setText(p.protocol);}}));
            g.addView(protoV);
            g.addView(tv("API 路径 chatPath（可空，默认 /chat/completions）",12,muted,true));
            EditText pathE=input("/chat/completions",p.chatPath);g.addView(pathE);
            g.addView(tv("HTTP 代理 host:port（可空）",12,muted,true));
            EditText proxyE=input("127.0.0.1:7890",p.proxy);g.addView(proxyE);
            g.addView(tv("自定义请求头（每行 名称: 值）",12,muted,true));
            EditText headE=input("X-Custom: value",p.extraHeaders);
            multiInput(headE,2);g.addView(headE);
            g.addView(tv("自定义请求体 JSON（合并发送，model/messages 等受保护）",12,muted,true));
            EditText bodyE=input("{\"top_p\":0.9}",p.customBody);
            multiInput(bodyE,2);g.addView(bodyE);
            String[][] sws={{"Response API（/responses）","resp"},
                {"回传历史思考过程","pass"},{"获取账户余额","bal"}};
            for(String[] sw:sws){
                LinearLayout sr=row();sr.setMinimumHeight(dp(46));
                TextView sl=tv(sw[0],13.5f,text,false);
                sl.setLayoutParams(new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT,1));
                sr.addView(sl);
                Switch sww=styledSwitch();sww.setMinimumHeight(dp(40));
                sww.setChecked(sw[1].equals("resp")?p.responseApi
                    :sw[1].equals("pass")?p.passReasoning:p.showBalance);
                final String k=sw[1];
                sww.setOnCheckedChangeListener((b,c)->{
                    if(k.equals("resp"))p.responseApi=c;
                    else if(k.equals("pass"))p.passReasoning=c;
                    else p.showBalance=c;
                    saveAiState();
                    if(k.equals("bal")&&c)fetchBalance(p);});
                sr.addView(sww);g.addView(sr);}
            TextView hint=tv("高级参数随请求发送；接口不支持思考深度时会自动去掉 reasoning_effort 重试由服务端决定。",
                11.5f,muted,false);
            hint.setLineSpacing(0,1.45f);hint.setPadding(0,dp(8),0,0);
            g.addView(hint);body.addView(g);
            Button save=btn("保存高级设置",true);
            LinearLayout.LayoutParams slp=new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,dp((screenDpW()<350||getResources().getConfiguration().fontScale>1.15f)?54:40));
            slp.setMargins(dp(14),dp(8),dp(14),0);save.setLayoutParams(slp);
            save.setOnClickListener(v->{
                p.temperature=tempE.getText().toString().trim();
                p.maxTokens=maxE.getText().toString().trim();
                p.chatPath=pathE.getText().toString().trim();
                p.proxy=proxyE.getText().toString().trim();
                p.extraHeaders=headE.getText().toString().trim();
                String cb=bodyE.getText().toString().trim();
                if(cb.length()>0&&!(cb.startsWith("{")&&cb.endsWith("}"))){
                    infoDialog("高级设置","自定义请求体必须是 JSON 对象。");return;}
                p.customBody=cb;
                saveAiState();notify("已保存");});
            body.addView(save);
        };
        tabCfg.setOnClickListener(v->showCfg[0].run());
        tabAdv.setOnClickListener(v->showAdv[0].run());
        tabModel.setOnClickListener(v->{
            showModels[0].run();
            if(p.baseUrl.trim().length()>0)
                fetchModels(p,()->{if(page.equals("aiprovider"))showModels[0].run();});
        });
        showCfg[0].run();
    }
    // Edit one model: display name + context length persist per
    // model; default/favourite/delete stay flat rows below.
    void showEditModelSheet(AiCore.Provider p,String model,Runnable after){
        LinearLayout list=col();
        list.addView(tv(model,14,text,true));
        list.addView(tv("能力："+AiExt.capabilityTags(model)
            +" · "+AiCore.contextLabel(
                AiCore.modelContextLength(p,model)),12,muted,false));
        list.addView(groupTitle("显示名（可空）"));
        EditText nameE=input("显示名",p.modelNames.containsKey(model)
            ?p.modelNames.get(model):"");
        list.addView(nameE);
        list.addView(groupTitle("上下文长度"));
        EditText ctxE=input("1000000",String.valueOf(
            AiCore.modelContextLength(p,model)));
        ctxE.setInputType(InputType.TYPE_CLASS_NUMBER);
        list.addView(ctxE);
        LinearLayout presets=row();
        String[][] pv={{"128K","128000"},{"200K","200000"},
            {"1M","1000000"}};
        for(String[] pr:pv){
            TextView t=tv(pr[0],12.5f,accent,true);
            t.setGravity(Gravity.CENTER);t.setMinimumHeight(dp(40));
            t.setBackground(new RippleDrawable(
                ColorStateList.valueOf(accentSoft),null,
                round(0xFFFFFFFF,UiTokens.RADIUS,0)));
            final String val=pr[1];
            t.setOnClickListener(v->ctxE.setText(val));
            presets.addView(t,new LinearLayout.LayoutParams(0,dp(40),1));}
        list.addView(presets);
        Button save=sheetPrimary("保存模型设置");
        save.setOnClickListener(v->{
            String nm=nameE.getText().toString().trim();
            if(nm.length()==0||nm.equals(model))p.modelNames.remove(model);
            else p.modelNames.put(model,nm);
            try{int cv=Integer.parseInt(ctxE.getText().toString().trim());
                if(cv>0)p.modelCtx.put(model,cv);
                else notify("上下文长度应为正整数");}catch(Exception e){
                notify("上下文长度应为正整数");return;}
            saveAiState();
            if(sheetRef[0]!=null)sheetRef[0].dismiss();
            notify("模型设置已保存");after.run();});
        list.addView(save);
        String[] items={"设为默认模型",
            p.favModels.contains(model)?"取消收藏":"收藏模型","删除模型"};
        Runnable[] acts={
            ()->{p.model=model;setCurrentProvider(p);saveAiState();after.run();},
            ()->{if(p.favModels.contains(model))p.favModels.remove(model);
                 else p.favModels.add(model);saveAiState();after.run();},
            ()->confirmDialog("删除模型","从列表删除「"+model+"」？",()->{
                p.models.remove(model);p.favModels.remove(model);
                p.modelNames.remove(model);p.modelCtx.remove(model);
                if(model.equals(p.model))p.model=p.models.isEmpty()?"":p.models.get(0);
                saveAiState();after.run();})};
        for(int i=0;i<items.length;i++){
            LinearLayout r=row();r.setMinimumHeight(dp(48));
            r.setPadding(dp(6),0,dp(6),0);
            r.setBackground(new RippleDrawable(
                ColorStateList.valueOf(accentSoft),null,
                round(0xFFFFFFFF,UiTokens.RADIUS,0)));
            TextView t=tv(items[i],13.5f,i==2?danger:text,false);
            t.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT,1));
            r.addView(t);
            if(i==0&&model.equals(p.model)){
                ToolIconView tk=new ToolIconView(this,"tick",dark,accent);
                tk.setLayoutParams(new LinearLayout.LayoutParams(dp(20),dp(20)));
                r.addView(tk);}
            final Runnable a=acts[i];
            r.setOnClickListener(v->{
                if(sheetRef[0]!=null)sheetRef[0].dismiss();a.run();});
            list.addView(r);list.addView(divider());
        }
        showCategorizedSheet("编辑模型",p.name,list);
    }
    void fetchBalance(AiCore.Provider p){
        new Thread(()->{
            String[] paths={"/user/balance","/dashboard/billing/credit_grants",
                "/v1/user/balance","/balance"};
            String msg=null;
            for(String path:paths){try{
                String body=httpGet(AiCore.normalizeBase(p.baseUrl)+path,p.apiKey);
                msg=body.length()>300?body.substring(0,300):body;break;
            }catch(Exception e){msg=e.getMessage();}}
            final String fm=msg;
            runOnUiThread(()->infoDialog("账户余额",
                fm==null?"接口不支持余额查询。":fm));}).start();}
    final java.util.HashSet<String> netBusy=new java.util.HashSet<String>();
    void testProvider(AiCore.Provider p){
        if(!netBusy.add("test:"+p.id)){notify("正在测试连接，请稍候");return;}
        notify("正在测试连接…");
        new Thread(()->{try{
            String body=httpGet(AiCore.modelsUrl(p.baseUrl),p.apiKey);
            ArrayList<String> ms=AiCore.parseModels(body);
            runOnUiThread(()->infoDialog("连接成功",
                "接口可用，返回 "+ms.size()+" 个模型。"));
        }catch(Exception e){runOnUiThread(()->infoDialog("连接失败",
            e.getMessage()==null?""+e:e.getMessage()));}
        finally{netBusy.remove("test:"+p.id);}}).start();}
    // Fetch offers models; nothing is added until the user ticks
    // and confirms. Refresh never clears/overwrites added models,
    // favourites, the default, or per-model edits.
    void fetchModels(AiCore.Provider p,Runnable after){
        if(p.baseUrl.trim().length()==0){
            notify("请先填写接口地址");return;}
        if(!netBusy.add("fetch:"+p.id)){notify("正在拉取模型，请稍候");return;}
        notify("正在拉取模型…");
        new Thread(()->{
            try{
                String body=httpGet(AiCore.modelsUrl(p.baseUrl),p.apiKey);
                ArrayList<String> models=AiCore.parseModels(body);
                runOnUiThread(()->{
                    if(models.isEmpty()){
                        notify("拉取失败：接口没有返回模型列表");return;}
                    showModelPickSheet(p,models,after);});
            }catch(Exception e){
                String msg=e.getMessage()==null?e.toString()
                    :e.getMessage();
                if(msg.length()>90)msg=msg.substring(0,90);
                final String fm=msg;
                runOnUiThread(()->notify("拉取模型失败："+fm));
            }finally{netBusy.remove("fetch:"+p.id);}
        }).start();
    }
    void showModelPickSheet(AiCore.Provider p,
            ArrayList<String> fetched,Runnable after){
        LinearLayout list=col();
        EditText search=input("搜索模型","");
        list.addView(search);
        LinearLayout tools=row();tools.setMinimumHeight(dp(40));
        TextView count=tv("",12,muted,false);
        count.setLayoutParams(new LinearLayout.LayoutParams(0,
            ViewGroup.LayoutParams.WRAP_CONTENT,1));
        tools.addView(count);
        TextView all=tv("全选",12.5f,accent,true);
        all.setGravity(Gravity.CENTER);all.setMinimumHeight(dp(40));
        all.setPadding(dp(10),0,dp(10),0);
        tools.addView(all);
        TextView none=tv("取消全选",12.5f,muted,false);
        none.setGravity(Gravity.CENTER);none.setMinimumHeight(dp(40));
        none.setPadding(dp(10),0,dp(4),0);
        tools.addView(none);
        list.addView(tools);list.addView(divider());
        LinearLayout rows=col();list.addView(rows);
        final java.util.HashSet<String> selected=
            new java.util.HashSet<String>();
        Button add=sheetPrimary("添加所选模型");
        Runnable[] render=new Runnable[1];
        render[0]=()->{
            rows.removeAllViews();
            ArrayList<String> vis=AiCore.filterModels(fetched,
                search.getText().toString());
            int addedAlready=0;
            for(String m:vis)if(p.models.contains(m))addedAlready++;
            int addedTotal=0;
            for(String m:fetched)if(p.models.contains(m))addedTotal++;
            count.setText("共 "+fetched.size()+" 个 · 已添加 "
                +addedTotal+" · 新勾选 "+selected.size());
            add.setText(selected.isEmpty()?"添加所选模型"
                :"添加 "+selected.size()+" 个模型");
            if(vis.isEmpty()){
                TextView e=tv("没有匹配的模型",13,muted,false);
                e.setGravity(Gravity.CENTER);
                e.setPadding(0,dp(20),0,dp(20));rows.addView(e);}
            for(String m:vis){
                boolean already=p.models.contains(m);
                boolean on=selected.contains(m);
                LinearLayout r=row();r.setMinimumHeight(dp(54));
                r.setPadding(dp(4),dp(3),dp(4),dp(3));
                r.setBackground(on?flatTint(accentSoft)
                    :new RippleDrawable(ColorStateList.valueOf(accentSoft),
                        null,round(0xFFFFFFFF,UiTokens.RADIUS,0)));
                FrameLayout box=new FrameLayout(this);
                // already-added: grey disabled tick; only NEW ticks blue
                box.setBackground(round(already?border
                    :(on?accentFill:Color.TRANSPARENT),
                    UiTokens.RADIUS,already?border:accent));
                if(already||on){ToolIconView tk=new ToolIconView(this,"tick",
                        dark,already?muted:0xFFFFFFFF);
                    tk.setLayoutParams(new FrameLayout.LayoutParams(
                        dp(20),dp(20)));box.addView(tk);}
                r.addView(box,new LinearLayout.LayoutParams(dp(20),dp(20)));
                r.addView(spacerW(10));
                LinearLayout tx=col();
                TextView lb=tv(m,13.5f,already?muted:text,on);
                lb.setSingleLine(false);lb.setMaxLines(2);
                lb.setEllipsize(null);tx.addView(lb);
                tx.addView(tv(AiExt.capabilityTags(m)+" · "
                    +AiCore.contextLabel(AiCore.migrateContextLength(
                        p.contextLength))
                    +(already?" · 已添加":""),11,muted,false));
                tx.setLayoutParams(new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT,1));
                r.addView(tx);
                if(!already){
                    final String fm=m;
                    r.setOnClickListener(v->{
                        if(selected.contains(fm))selected.remove(fm);
                        else selected.add(fm);
                        render[0].run();});}
                rows.addView(r);rows.addView(divider());
            }
        };
        all.setOnClickListener(v->{
            for(String m:AiCore.filterModels(fetched,
                    search.getText().toString()))
                if(!p.models.contains(m))selected.add(m);
            render[0].run();});
        none.setOnClickListener(v->{selected.clear();render[0].run();});
        search.addTextChangedListener(new android.text.TextWatcher(){
            public void beforeTextChanged(CharSequence a,int b,int c,int d){}
            public void onTextChanged(CharSequence a,int b,int c,int d){}
            public void afterTextChanged(android.text.Editable e){
                render[0].run();}});
        add.setOnClickListener(v->{
            if(selected.isEmpty()){notify("请先勾选要添加的模型");return;}
            int n=AiCore.addSelectedModels(p,fetched,selected);
            saveAiState();
            if(sheetRef[0]!=null)sheetRef[0].dismiss();
            notify("已添加 "+n+" 个模型");
            if(after!=null)after.run();});
        Button cancel=sheetSecondary("取消");
        cancel.setOnClickListener(v->{
            if(sheetRef[0]!=null)sheetRef[0].dismiss();});
        list.addView(sheetBtnRow(cancel,add));
        render[0].run();
        showCategorizedSheet("选择要添加的模型",p.name,list);
    }

    // ---------- YuPy-aligned: extensions / assistants / usage ----------
    void showAiExtensions(String kind){draftScope="extlist:"+kind;
        page="aiext";applyTheme();
        LinearLayout root=col();root.setBackgroundColor(bg);
        root.addView(blueAppBar("扩展管理",true,null));
        // flat text tabs + accent underline (no big capsules)
        LinearLayout tabs=row();tabs.setBackgroundColor(surface);
        tabs.setPadding(dp(8),dp(3),dp(8),dp(3));
        for(int i=0;i<AiExt.EXT_KINDS.length;i++){
            final String k=AiExt.EXT_KINDS[i];
            boolean on=k.equals(kind);
            LinearLayout cell=col();cell.setGravity(Gravity.CENTER);
            TextView t=tv(AiExt.EXT_LABELS[i],13,on?accent:muted,on);
            t.setSingleLine(true);t.setGravity(Gravity.CENTER);
            t.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,dp(31)));
            cell.addView(t);
            View under=new View(this);
            under.setBackgroundColor(on?accent:Color.TRANSPARENT);
            under.setLayoutParams(new LinearLayout.LayoutParams(dp(28),dp(3)));
            cell.addView(under);
            cell.setLayoutParams(new LinearLayout.LayoutParams(
                0,dp(UiTokens.SEG_DP),1));
            cell.setOnClickListener(v->showAiExtensions(k));
            tabs.addView(cell);
        }
        root.addView(tabs);root.addView(divider());
        LinearLayout body=col();body.setPadding(0,dp(2),0,dp(12));
        String desc=kind.equals("quick")?"点一条直接发送，长按编辑或删除。"
            :kind.equals("mode")?"开启后每次对话都注入这段提示词。"
            :kind.equals("world")?"消息命中关键词时注入条目；不填关键词则每次注入。"
            :"开启后作为技能说明注入，模型按它做事。";
        TextView d=tv(desc,12,muted,false);d.setPadding(dp(14),dp(6),dp(14),dp(2));
        body.addView(d);
        LinearLayout g=card();boolean any=false;
        for(AiExt.Ext e:aiExts){
            if(!e.kind.equals(kind))continue;any=true;
            LinearLayout r=row();r.setMinimumHeight(dp(48));
            r.setPadding(dp(2),dp(4),dp(2),dp(4));
            LinearLayout tx=col();
            tx.addView(tv(e.name.length()>0?e.name:e.content,13.5f,text,false));
            TextView sub=tv(e.content+(e.keywords.length()>0?" · 关键词："+e.keywords:""),
                11.5f,muted,false);
            sub.setSingleLine(false);
            sub.setMaxLines(4); // preview cap; full text in edit sheet
            tx.addView(sub);
            tx.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT,1));
            r.addView(tx);
            final AiExt.Ext fe=e;
            if(kind.equals("quick")){
                TextView send=tv("发送",12.5f,accent,true);
                send.setGravity(Gravity.CENTER);
                send.setMinWidth(dp(44));send.setMinimumHeight(dp(40));
                send.setPadding(dp(10),dp(8),dp(4),dp(8));
                send.setOnClickListener(v->{showAiChat("");sendAi(fe.content);});
                r.addView(send);
            }else{
                Switch sw=styledSwitch();sw.setMinimumHeight(dp(40));sw.setChecked(e.enabled);
                sw.setOnCheckedChangeListener((b,c)->{fe.enabled=c;saveAiState();});
                r.addView(sw);
            }
            r.setOnLongClickListener(v->{editExt(fe,kind);return true;});
            r.setOnClickListener(v->editExt(fe,kind));
            g.addView(r);g.addView(divider());
        }
        if(!any){TextView e=tv("暂无条目。\n点下方「新增」添加，开启后会注入 AI 对话。",13,muted,false);e.setLineSpacing(0,1.5f);e.setPadding(dp(2),dp(16),dp(2),dp(8));g.addView(e);}
        body.addView(g);
        Button add=btn("＋ 新增"+AiExt.extLabel(kind),false);
        LinearLayout.LayoutParams alp=new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,dp(40));
        alp.setMargins(dp(14),dp(8),dp(14),0);add.setLayoutParams(alp);
        add.setOnClickListener(v->editExt(new AiExt.Ext(kind,"",""),kind));
        body.addView(add);
        root.addView(scroll(body),new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,0,1));
        setRoot(root);
    }
    void editExt(AiExt.Ext e,String kind){
        draftScope="ext:"+kind+":"+e.id;
        boolean isNew=!aiExts.contains(e);
        LinearLayout list=col();
        EditText nameE=input("名称（可空，自动取首行）",e.name);list.addView(nameE);
        EditText contentE=input(kind.equals("quick")?"要发送的消息内容"
            :kind.equals("mode")?"注入的提示词，如：始终用表格回答"
            :kind.equals("world")?"条目内容，如：实验网段是 192.168.1.0/24"
            :"技能说明，如：排障先给思路再下命令",e.content);
        multiInput(contentE,3);list.addView(contentE);
        EditText kwE=null;
        if(kind.equals("world")){kwE=input("触发关键词（逗号分隔，可空）",e.keywords);list.addView(kwE);}
        final EditText fkw=kwE;
        Button save=btn("保存",true);
        save.setLayoutParams(new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,dp(40)));
        save.setOnClickListener(v->{
            String c=contentE.getText().toString().trim();
            if(c.length()==0){infoDialog("扩展管理","内容不能为空。");return;}
            e.name=nameE.getText().toString().trim();
            if(e.name.length()==0)e.name=c.split("\n")[0];
            e.content=c;if(fkw!=null)e.keywords=fkw.getText().toString().trim();
            if(isNew)aiExts.add(e);
            saveAiState();
            if(sheetRef[0]!=null)sheetRef[0].dismiss();
            showAiExtensions(kind);});
        list.addView(save);
        if(!isNew){
            Button del=btn("删除",false);del.setTextColor(danger);
            del.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,dp(40)));
            del.setOnClickListener(v->confirmDialog("删除","删除「"+e.name+"」？",()->{
                aiExts.remove(e);saveAiState();if(sheetRef[0]!=null)sheetRef[0].dismiss();showAiExtensions(kind);}));
            list.addView(del);
        }
        showCategorizedSheet((isNew?"新增":"编辑")+AiExt.extLabel(kind),"",list);
    }
    void showAssistantMenu(View anchor){
        java.util.ArrayList<String[]> mi=new java.util.ArrayList<String[]>();
        java.util.ArrayList<Runnable> ma=new java.util.ArrayList<Runnable>();
        AiExt.Assistant cur=curAssistant();
        for(AiExt.Assistant a:aiAssistants){
            final AiExt.Assistant fa=a;
            mi.add(new String[]{"spark",a.name,
                (cur!=null&&a.id.equals(cur.id)?"当前 · ":"")
                +(a.prompt.length()>0?"自定义助手":"内置助手")});
            ma.add(()->{aiAssistantId=fa.id;saveAiState();showAiChat("");});
        }
        mi.add(new String[]{"settings","管理助手",""});
        ma.add(()->showAiAssistants());
        yuMenu(anchor,"选择助手",mi.toArray(new String[0][]),
            ma.toArray(new Runnable[0]));
    }
    void showAiAssistants(){draftScope="page:aiassistants";
        page="aiassist";applyTheme();
        LinearLayout root=col();root.setBackgroundColor(bg);
        root.addView(blueAppBar("助手",true,null));
        LinearLayout body=col();body.setPadding(0,dp(4),0,dp(12));
        TextView hint=tv("点选设为当前助手；助手提示词会叠加到系统提示词。",12.5f,muted,false);
        hint.setPadding(dp(14),dp(4),dp(20),dp(6));body.addView(hint);
        LinearLayout g=card();
        AiExt.Assistant cur=curAssistant();
        for(AiExt.Assistant a:aiAssistants){
            LinearLayout r=row();r.setMinimumHeight(dp(52));
            r.setPadding(dp(2),dp(6),dp(2),dp(6));
            FrameLayout tile=new FrameLayout(this);
            tile.setBackground(round(accentSoft,8,0));
            ToolIconView aiv=new ToolIconView(this,"spark",dark,
                dark?0xFFA8CCFF:0xFF1756C4);
            {FrameLayout.LayoutParams tlp6=new FrameLayout.LayoutParams(dp(26),dp(26));tlp6.gravity=Gravity.CENTER;aiv.setLayoutParams(tlp6);}
            tile.addView(aiv);
            r.addView(tile,new LinearLayout.LayoutParams(dp(26),dp(26)));
            LinearLayout tx=col();tx.setPadding(dp(10),0,0,0);
            LinearLayout nameRow=row();
            TextView an=tv(a.name,14,text,cur!=null&&a.id.equals(cur.id));
            an.setSingleLine(true);an.setEllipsize(null);
            fitLabel(an,Math.max(100,screenDpW()-220));
            nameRow.addView(an);
            if(cur!=null&&a.id.equals(cur.id)){
                nameRow.addView(spacerW(6));
                nameRow.addView(tagChip("当前",onAccent,accentFill));}
            tx.addView(nameRow);
            TextView ap=tv(a.prompt.length()>0?a.prompt:"默认系统提示词",11.5f,muted,false);
            ap.setSingleLine(true);ap.setEllipsize(null);
            fitLabel(ap,Math.max(120,screenDpW()-150));
            tx.addView(ap);
            tx.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT,1));
            r.addView(tx);
            final AiExt.Assistant fa=a;
            ToolIconView editBtn=yuIconBtn("edit");
            editBtn.setContentDescription("编辑助手");
            editBtn.setLayoutParams(new LinearLayout.LayoutParams(dp(40),dp(40)));
            editBtn.setOnClickListener(v->editAssistant(fa));
            r.addView(editBtn);
            r.setOnClickListener(v->{aiAssistantId=fa.id;saveAiState();showAiAssistants();});
            r.setOnLongClickListener(v->{editAssistant(fa);return true;});
            g.addView(r);g.addView(divider());
        }
        body.addView(g);
        Button add=btn("＋ 新增助手",true);
        LinearLayout.LayoutParams alp=new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,dp(40));
        alp.setMargins(dp(14),dp(8),dp(14),0);add.setLayoutParams(alp);
        add.setOnClickListener(v->editAssistant(new AiExt.Assistant("","")));
        body.addView(add);
        root.addView(scroll(body),new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,0,1));
        setRoot(root);
    }
    void editAssistant(AiExt.Assistant a){
        draftScope="assistant:"+a.id;
        boolean isNew=!aiAssistants.contains(a);
        LinearLayout list=col();
        EditText nameE=input("助手名称",a.name);list.addView(nameE);
        EditText promptE=input("助手提示词（叠加到系统提示词）",a.prompt);
        multiInput(promptE,3);list.addView(promptE);
        Button save=btn("保存",true);
        save.setLayoutParams(new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,dp(40)));
        save.setOnClickListener(v->{
            String n=nameE.getText().toString().trim();
            if(n.length()==0){infoDialog("助手","名称不能为空。");return;}
            a.name=n;a.prompt=promptE.getText().toString().trim();
            if(isNew)aiAssistants.add(a);
            saveAiState();
            if(sheetRef[0]!=null)sheetRef[0].dismiss();
            showAiAssistants();});
        list.addView(save);
        if(!isNew&&aiAssistants.size()>1){
            Button del=btn("删除助手",false);del.setTextColor(danger);
            del.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,dp(42)));
            del.setOnClickListener(v->confirmDialog("删除助手","删除「"+a.name+"」？",()->{
                aiAssistants.remove(a);saveAiState();if(sheetRef[0]!=null)sheetRef[0].dismiss();showAiAssistants();}));
            list.addView(del);
        }
        showCategorizedSheet(isNew?"新增助手":"编辑助手","",list);
    }
    void showAiUsage(){
        page="aiusage";applyTheme();
        LinearLayout root=col();root.setBackgroundColor(bg);
        root.addView(blueAppBar("使用统计",true,null));
        LinearLayout body=col();body.setPadding(0,dp(4),0,dp(12));
        int[] u=AiExt.usage(aiSessions);
        int msgs=0;for(AiCore.Session s:aiSessions)msgs+=AiCore.turnCount(s);
        LinearLayout g=card();
        String[][] rows={{"会话数",aiSessions.size()+" 个"},{"对话轮数",msgs+" 轮"},
            {"输入 Token（估算）","↑ "+u[0]},{"输出 Token（估算）","↓ "+u[1]},
            {"工具调用",u[2]+" 次"},{"上下文保留",AiExt.keepLabel(aiKeep)},
            {"思考深度",AiExt.thinkingLabel(aiThinking)},{"联网搜索",aiWeb?"已开启":"已关闭"}};
        for(String[] r:rows){
            LinearLayout row=row();row.setMinimumHeight(dp(46));
            TextView lb=tv(r[0],13.5f,text,false);
            lb.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT,1));
            row.addView(lb);row.addView(tv(r[1],12.5f,muted,false));
            g.addView(row);g.addView(divider());
        }
        body.addView(g);
        LinearLayout hg=card();
        hg.addView(tv("最近 14 天活跃（消息数）",13,text,true));
        int[] days=new int[14];long today=System.currentTimeMillis()/86400000L;
        for(AiCore.Session ss:aiSessions)for(AiCore.Msg mm:AiCore.snapshot(ss)){
            long d=today-mm.ts/86400000L;
            if(d>=0&&d<14)days[13-(int)d]++;}
        int mx=1;for(int v:days)mx=Math.max(mx,v);
        LinearLayout bars=row();bars.setGravity(Gravity.BOTTOM);
        bars.setPadding(0,dp(10),0,dp(2));
        for(int v:days){
            View bar=new View(this);
            bar.setBackground(round(v==0?border:accent,3,0));
            LinearLayout.LayoutParams blp=new LinearLayout.LayoutParams(
                0,dp(6+54*v/mx),1);
            blp.setMargins(dp(2),0,dp(2),0);bar.setLayoutParams(blp);
            bars.addView(bar);}
        hg.addView(bars);
        hg.addView(tv("13 天前 → 今天",11f,muted,false));
        body.addView(hg);
        TextView note=tv("Token 为本地估算（按字数），实际以供应商账单为准。",12,muted,false);
        note.setPadding(dp(14),dp(6),dp(20),0);body.addView(note);
        root.addView(scroll(body),new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,0,1));
        setRoot(root);
    }
    // ---------- permission / system prompt / tools / MCP ----------
    void showAiPerm(){
        page="aiperm";applyTheme();
        LinearLayout root=col();root.setBackgroundColor(bg);
        root.addView(blueAppBar("工具权限",true,null));
        LinearLayout body=col();body.setPadding(0,dp(4),0,dp(12));
        LinearLayout g=card();
        String[][] opts={{"readonly","只读","AI 只能读取拓扑/配置与测试，不能修改"},
            {"ask","询问用户","写操作先弹窗确认（默认）"},
            {"full","完全权限","AI 直接操作，不再询问"}};
        for(int i=0;i<opts.length;i++){
            String[] o=opts[i];
            LinearLayout r=row();r.setMinimumHeight(dp(52));
            r.setPadding(dp(2),dp(6),dp(2),dp(6));
            r.setBackground(new RippleDrawable(ColorStateList.valueOf(accentSoft),
                null,round(0xFFFFFFFF,10,0)));
            LinearLayout tx=col();
            tx.addView(tv(o[1],14,text,aiPermLevel.equals(o[0])));
            tx.addView(tv(o[2],11.5f,muted,false));
            tx.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT,1));
            r.addView(tx);
            if(aiPermLevel.equals(o[0]))r.addView(tv("✓",16,accent,true));
            final String v=o[0];
            r.setOnClickListener(x->{aiPermLevel=v;saveAiState();showAiPerm();});
            g.addView(r);
            if(i<opts.length-1)g.addView(divider());
        }
        body.addView(g);
        if(!aiAlways.isEmpty()){
            LinearLayout g2=card();
            g2.addView(tv("已「总是允许」的类别",12,muted,true));
            for(String cat:new ArrayList<String>(aiAlways)){
                LinearLayout r=row();r.setMinimumHeight(dp(44));
                TextView lb=tv(AiCore.categoryLabel(cat),13.5f,text,false);
                lb.setLayoutParams(new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT,1));
                r.addView(lb);
                TextView revoke=tv("撤销",12.5f,danger,false);
                revoke.setPadding(dp(10),dp(6),dp(2),dp(6));
                revoke.setGravity(Gravity.CENTER);
                revoke.setMinimumWidth(dp(52));revoke.setMinimumHeight(dp(40));
                revoke.setLayoutParams(new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,dp(40)));
                final String fc=cat;
                revoke.setOnClickListener(v->{
                    aiAlways.remove(fc);saveAiState();showAiPerm();});
                r.addView(revoke);g2.addView(r);
            }
            body.addView(g2);
        }
        // YuPy category overrides: 跟随全局/只读/询问/完全
        LinearLayout gc=card();
        gc.addView(tv("分类权限（覆盖全局）",12,muted,true));
        String[] pcats={"config","topology","sim","lab","file","settings","ui"};
        for(String cat:pcats){
            LinearLayout r=row();r.setMinimumHeight(dp(48));
            TextView lb=tv(AiCore.categoryLabel(cat),13.5f,text,false);
            lb.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT,1));
            r.addView(lb);
            String cur=aiPermCat.get(cat);
            TextView val=tv(cur==null||cur.equals("follow")?"跟随全局"
                :cur.equals("readonly")?"只读":cur.equals("full")?"完全权限":"询问用户",
                12.5f,accent,false);
            val.setPadding(dp(8),dp(6),dp(2),dp(6));
            final String fc=cat;
            r.setOnClickListener(v->menuDialog(AiCore.categoryLabel(fc),
                new String[]{"跟随全局","只读","询问用户","完全权限"},
                new Runnable[]{()->{aiPermCat.put(fc,"follow");saveAiState();showAiPerm();},
                    ()->{aiPermCat.put(fc,"readonly");saveAiState();showAiPerm();},
                    ()->{aiPermCat.put(fc,"ask");saveAiState();showAiPerm();},
                    ()->{aiPermCat.put(fc,"full");saveAiState();showAiPerm();}}));
            r.addView(val);gc.addView(r);gc.addView(divider());
        }
        body.addView(gc);
        LinearLayout gp=card();
        String[][] prefs={{"回复完成通知","notify"},{"显示 Token 行","token"}};
        for(String[] pr:prefs){
            LinearLayout r=row();r.setMinimumHeight(dp(48));
            TextView lb=tv(pr[0],13.5f,text,false);
            lb.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT,1));
            r.addView(lb);
            Switch sw=styledSwitch();sw.setMinimumHeight(dp(40));
            sw.setChecked(pr[1].equals("notify")?aiNotifyDone:aiShowTokenRow);
            final String k=pr[1];
            sw.setOnCheckedChangeListener((b,c)->{
                if(k.equals("notify"))aiNotifyDone=c;else aiShowTokenRow=c;
                saveAiState();});
            r.addView(sw);gp.addView(r);gp.addView(divider());
        }
        LinearLayout wr=row();wr.setMinimumHeight(dp(48));
        TextView wl=tv("搜索提供商",13.5f,text,false);
        wl.setLayoutParams(new LinearLayout.LayoutParams(0,
            ViewGroup.LayoutParams.WRAP_CONTENT,1));
        wr.addView(wl);
        wr.addView(tv(aiWebProvider.equals("duck")?"DuckDuckGo"
            :aiWebProvider.equals("sogou")?"搜狗":"Bing",12.5f,accent,false));
        wr.setOnClickListener(v->menuDialog("搜索提供商",
            new String[]{"Bing","DuckDuckGo","搜狗"},
            new Runnable[]{()->{aiWebProvider="bing";saveAiState();showAiPerm();},
                ()->{aiWebProvider="duck";saveAiState();showAiPerm();},
                ()->{aiWebProvider="sogou";saveAiState();showAiPerm();}}));
        gp.addView(wr);
        LinearLayout lr=row();lr.setMinimumHeight(dp(48));
        TextView ll=tv("工具调用记录",13.5f,text,false);
        ll.setLayoutParams(new LinearLayout.LayoutParams(0,
            ViewGroup.LayoutParams.WRAP_CONTENT,1));
        lr.addView(ll);lr.addView(tv(aiToolLog.size()+" 条 ›",12.5f,muted,false));
        lr.setOnClickListener(v->showToolLog());
        gp.addView(lr);
        body.addView(gp);
        TextView note=tv("读取类工具（拓扑/配置/ping/检查）始终自动执行；"
            +"配置、拓扑、文件、设置、实验、模拟类写操作受此设置控制。",
            12,muted,false);
        note.setLineSpacing(0,1.5f);note.setPadding(dp(14),dp(6),dp(20),0);
        body.addView(note);
        root.addView(scroll(body),new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,0,1));
        setRoot(root);
    }
    void notifyReplyDone(AiCore.Session s){
        try{
            android.app.NotificationManager nm=(android.app.NotificationManager)
                getSystemService(NOTIFICATION_SERVICE);
            if(android.os.Build.VERSION.SDK_INT>=26)
                nm.createNotificationChannel(new android.app.NotificationChannel(
                    "ai","AI 回复",android.app.NotificationManager.IMPORTANCE_DEFAULT));
            String prev="";
            for(AiCore.Msg m:AiCore.snapshot(s))
                if(m.role.equals("assistant"))prev=AiCore.turnText(m);
            if(prev.length()>80)prev=prev.substring(0,80);
            android.app.Notification n=new android.app.Notification.Builder(this,"ai")
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle("AI 回复完成").setContentText(prev)
                .setAutoCancel(true).build();
            nm.notify(7412,n);
        }catch(Exception e){}}
    void showToolLog(){
        page="aitoollog";applyTheme();
        LinearLayout root=col();root.setBackgroundColor(bg);
        root.addView(blueAppBar("工具调用记录",true,null));
        LinearLayout body=col();body.setPadding(0,dp(4),0,dp(12));
        if(aiToolLog.isEmpty()){
            TextView e=tv("暂无工具调用记录。",13,muted,false);
            e.setPadding(dp(14),dp(16),dp(20),0);body.addView(e);
        }else{
            LinearLayout g=card();
            for(String line:aiToolLog){
                String[] a=line.split("\t",4);
                LinearLayout r=col();r.setPadding(dp(2),dp(7),dp(2),dp(7));
                r.addView(tv((a.length>1?a[1]:"")+" · "
                    +(a.length>2?a[2]:""),13,text,true));
                r.addView(tv((a.length>0?a[0]:"")
                    +(a.length>3&&a[3].length()>0?"  "+a[3]:""),11.5f,muted,false));
                g.addView(r);g.addView(divider());
            }
            body.addView(g);
            Button clr=btn("清空记录",false);
            LinearLayout.LayoutParams clp=new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,dp((screenDpW()<350||getResources().getConfiguration().fontScale>1.15f)?54:40));
            clp.setMargins(dp(14),dp(8),dp(14),0);clr.setLayoutParams(clp);
            clr.setTextColor(danger);
            clr.setOnClickListener(v->confirmDialog("清空记录",
                "清空全部工具调用记录？",()->{
                    aiToolLog.clear();saveAiState();showToolLog();}));
            body.addView(clr);
        }
        root.addView(scroll(body),new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,0,1));
        setRoot(root);
    }
    void showAiSystem(){
        page="aisystem";applyTheme();
        LinearLayout root=col();root.setBackgroundColor(bg);
        root.addView(blueAppBar("系统提示词",true,null));
        LinearLayout body=col();body.setPadding(0,dp(4),0,dp(12));
        LinearLayout g=card();
        TextView hint=tv("定义 AI 的角色与工作流程，修改后对新对话生效。",
            12,muted,false);
        hint.setPadding(0,0,0,dp(8));g.addView(hint);
        EditText et=new EditText(this);
        et.setText(systemPrompt());et.setTextSize(13);et.setTextColor(text);
        bindDraft(et,"aisystem");
        et.setBackground(round(surface2,12,border));
        et.setPadding(dp(12),dp(10),dp(12),dp(10));
        et.setMinLines(12);et.setGravity(Gravity.TOP);
        g.addView(et);body.addView(g);
        Button save=btn("保存",true);
        LinearLayout.LayoutParams slp=new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,dp(40));
        slp.setMargins(dp(14),dp(8),dp(14),0);save.setLayoutParams(slp);
        save.setOnClickListener(v->{
            aiSystemPrompt=et.getText().toString();
            drafts.clear("aisystem");saveDrafts();saveAiState();
            notify("系统提示词已保存");});
        body.addView(save);
        Button restore=btn("恢复默认",false);
        LinearLayout.LayoutParams rlp=new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,dp(40));
        rlp.setMargins(dp(14),dp(8),dp(14),0);restore.setLayoutParams(rlp);
        restore.setOnClickListener(v->confirmDialog("恢复默认",
            "恢复内置系统提示词？",()->{
                aiSystemPrompt="";drafts.clear("aisystem");saveDrafts();
                saveAiState();showAiSystem();}));
        body.addView(restore);
        root.addView(scroll(body),new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,0,1));
        setRoot(root);
    }
    void showAiTools(){
        page="aitools";applyTheme();
        LinearLayout root=col();root.setBackgroundColor(bg);
        root.addView(blueAppBar("工具列表",true,null));
        LinearLayout body=col();body.setPadding(0,dp(4),0,dp(12));
        TextView head=tv("内置工具 "+AiCore.ALL_TOOLS.length
            +" 个，关闭后 AI 不再调用。",12.5f,muted,false);
        head.setPadding(dp(14),dp(4),dp(20),dp(4));body.addView(head);
        String[] cats={"read","config","topology","sim","lab","file","settings","ui"};
        for(String cat:cats){
            LinearLayout g=card();
            g.addView(tv(AiCore.categoryLabel(cat),11.5f,muted,true));
            boolean any=false;
            for(String name:AiCore.ALL_TOOLS){
                if(!AiCore.category(name).equals(cat))continue;
                any=true;
                LinearLayout r=row();r.setMinimumHeight(dp(46));
                r.setPadding(dp(2),dp(4),dp(2),dp(4));
                LinearLayout tx=col();
                tx.addView(tv(AiCore.toolLabel(name),13.5f,text,false));
                tx.addView(tv(name,11,muted,false));
                tx.setLayoutParams(new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT,1));
                r.addView(tx);
                Switch sw=styledSwitch();sw.setMinimumHeight(dp(40));
                sw.setChecked(!aiToolOff.contains(name));
                final String fn=name;
                sw.setOnCheckedChangeListener((b,checked)->{
                    if(checked)aiToolOff.remove(fn);else aiToolOff.add(fn);
                    saveAiState();});
                r.addView(sw);g.addView(r);g.addView(divider());
            }
            if(any)body.addView(g);
        }
        root.addView(scroll(body),new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,0,1));
        setRoot(root);
    }
    void showAiMcp(){draftScope="page:aimcp";
        page="aimcp";applyTheme();
        LinearLayout root=col();root.setBackgroundColor(bg);
        root.addView(blueAppBar("MCP 服务器",true,null));
        LinearLayout body=col();body.setPadding(0,dp(4),0,dp(12));
        TextView hint=tv("添加 MCP 服务器（Streamable HTTP），验证后其工具会"
            +"一起提供给 AI 调用。内置工具始终可用。",
            12,muted,false);
        hint.setLineSpacing(0,1.4f);hint.setPadding(dp(14),dp(6),dp(14),dp(2));
        body.addView(hint);
        LinearLayout builtin=card();
        LinearLayout br=row();br.setMinimumHeight(dp(46));
        FrameLayout btile=new FrameLayout(this);
        btile.setBackground(round(accentSoft,8,0));
        ToolIconView biv=new ToolIconView(this,"term",dark,
            dark?0xFFA8CCFF:0xFF1756C4);
        FrameLayout.LayoutParams bip=new FrameLayout.LayoutParams(dp(26),dp(26));
        bip.gravity=Gravity.CENTER;biv.setLayoutParams(bip);
        btile.addView(biv);
        br.addView(btile,new LinearLayout.LayoutParams(dp(30),dp(30)));
        LinearLayout btx=col();btx.setPadding(dp(10),0,0,0);
        btx.addView(tv("内置工具",13.5f,text,true));
        btx.addView(tv(AiCore.ALL_TOOLS.length+" 个 · 已启用 "
            +(AiCore.ALL_TOOLS.length-aiToolOff.size())+" 个，点开逐个开关",11.5f,muted,false));
        btx.setLayoutParams(new LinearLayout.LayoutParams(0,
            ViewGroup.LayoutParams.WRAP_CONTENT,1));
        br.addView(btx);
        ToolIconView bch=new ToolIconView(this,"chevron",dark,muted);
        bch.setLayoutParams(new LinearLayout.LayoutParams(dp(UiTokens.CHEVRON_DP),dp(UiTokens.CHEVRON_DP)));
        br.addView(bch);
        br.setOnClickListener(v->showAiTools());
        builtin.addView(br);body.addView(builtin);
        if(aiExtServers.isEmpty()){
            TextView e=tv("未找到 MCP 服务器\n添加一个即可开始使用，验证后工具会加入 AI 工具列表。",
                13,muted,false);
            e.setLineSpacing(0,1.5f);e.setGravity(Gravity.CENTER);
            e.setPadding(dp(14),dp(28),dp(14),dp(20));body.addView(e);
        }else{
            LinearLayout g=card();
            for(int i=0;i<aiExtServers.size();i++){
                String[] srv=aiExtServers.get(i);
                LinearLayout r=row();r.setMinimumHeight(dp(48));
                r.setPadding(dp(2),dp(4),dp(2),dp(4));
                LinearLayout tx=col();
                tx.addView(tv(srv[0],13.5f,text,true));
                TextView sub=tv(srv[1]+" · "
                    +(srv[2].length()>2?"已验证":"未验证"),11.5f,muted,false);
                sub.setSingleLine(true);
                sub.setEllipsize(null);
                tx.addView(sub);
                tx.setLayoutParams(new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT,1));
                r.addView(tx);
                final String[] fsrv=srv;
                TextView verify=tv("验证",12.5f,accent,true);
                verify.setPadding(dp(10),dp(8),dp(4),dp(8));
                verify.setOnClickListener(v->verifyMcp(fsrv));
                r.addView(verify);
                TextView del=tv("删除",12.5f,danger,false);
                del.setPadding(dp(8),dp(8),dp(2),dp(8));
                del.setOnClickListener(v->confirmDialog("删除 MCP 服务器",
                    "删除「"+fsrv[0]+"」？",()->{
                        aiExtServers.remove(fsrv);saveAiState();showAiMcp();}));
                r.addView(del);g.addView(r);
                if(i<aiExtServers.size()-1)g.addView(divider());
            }
            body.addView(g);
        }
        LinearLayout g2=card();
        g2.addView(tv("名称",12,muted,true));
        EditText nameE=input("服务器名称","");g2.addView(nameE);
        g2.addView(tv("地址（MCP endpoint）",12,muted,true));
        EditText urlE=input("https://example.com/mcp","");g2.addView(urlE);
        body.addView(g2);
        Button add=btn("添加并验证",true);
        LinearLayout.LayoutParams alp=new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,dp(40));
        alp.setMargins(dp(14),dp(8),dp(14),0);add.setLayoutParams(alp);
        add.setOnClickListener(v->{
            String n=nameE.getText().toString().trim();
            String u=urlE.getText().toString().trim();
            if(n.length()==0||u.length()==0){
                infoDialog("外部 MCP","名称和地址都要填。");return;}
            String[] srv={n,u,""};
            aiExtServers.add(srv);saveAiState();verifyMcp(srv);});
        body.addView(add);
        root.addView(scroll(body),new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,0,1));
        setRoot(root);
    }
    void verifyMcp(String[] srv){
        if(!netBusy.add("mcp:"+srv[0]+"|"+srv[1])){
            notify("正在验证该服务器，请稍候");return;}
        notify("正在验证 MCP 服务器…");
        new Thread(()->{
            try{
                String init="{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"initialize\","
                    +"\"params\":{\"protocolVersion\":\"2024-11-05\",\"capabilities\":{},"
                    +"\"clientInfo\":{\"name\":\"YuTracer\",\"version\":\"2.5.0\"}}}";
                httpPost(srv[1],"",init);
                String list=httpPost(srv[1],"",
                    "{\"jsonrpc\":\"2.0\",\"id\":2,\"method\":\"tools/list\",\"params\":{}}");
                // SSE-wrapped replies: take last data: line
                if(list.contains("data:")){
                    String last="";
                    for(String ln:list.split("\n"))
                        if(ln.trim().startsWith("data:"))last=ln.trim().substring(5);
                    if(last.length()>0)list=last;
                }
                Map<String,Object> root=Json.map(new Json.P(list).val());
                List<Object> tools=Json.list(
                    Json.map(root.get("result")).get("tools"));
                StringBuilder defs=new StringBuilder("[");
                int n=0;
                for(Object o:tools){
                    Map<String,Object> t=Json.map(o);
                    String tn=Json.str(t,"name");
                    if(tn.length()==0)continue;
                    Object schema=t.get("inputSchema");
                    String schemaJson=schema==null
                        ?"{\"type\":\"object\",\"properties\":{}}"
                        :jsonOf(schema);
                    if(n>0)defs.append(",");
                    defs.append("{\"type\":\"function\",\"function\":{\"name\":")
                        .append(Json.q("ext_"+srv[0]+"_"+tn))
                        .append(",\"description\":")
                        .append(Json.q(Json.str(t,"description")))
                        .append(",\"parameters\":").append(schemaJson).append("}}");
                    n++;
                }
                defs.append("]");
                final int fn=n;
                runOnUiThread(()->{
                    srv[2]=defs.toString();saveAiState();
                    infoDialog("MCP 验证成功",
                        "「"+srv[0]+"」可用，"+fn+" 个工具已加入 AI 工具列表。");
                    if(page.equals("aimcp"))showAiMcp();});
            }catch(Exception e){
                runOnUiThread(()->infoDialog("MCP 验证失败",
                    (e.getMessage()==null?e.toString():e.getMessage())
                    +"\n检查地址是否为 Streamable HTTP MCP endpoint。"));
            }finally{netBusy.remove("mcp:"+srv[0]+"|"+srv[1]);}
        }).start();
    }
    String jsonOf(Object o){
        if(o==null)return "null";
        if(o instanceof String)return Json.q((String)o);
        if(o instanceof Number||o instanceof Boolean)return o.toString();
        if(o instanceof Map){
            StringBuilder b=new StringBuilder("{");boolean f=true;
            for(Map.Entry<String,Object> e:Json.map(o).entrySet()){
                if(!f)b.append(",");f=false;
                b.append(Json.q(e.getKey())).append(":").append(jsonOf(e.getValue()));}
            return b.append("}").toString();}
        if(o instanceof List){
            StringBuilder b=new StringBuilder("[");boolean f=true;
            for(Object v:Json.list(o)){if(!f)b.append(",");f=false;
                b.append(jsonOf(v));}
            return b.append("]").toString();}
        return Json.q(o.toString());
    }
    String callExtTool(String name,Map<String,Object> args){
        // ext_<server>_<tool>
        String rest=name.substring(4);
        for(String[] srv:aiExtServers){
            if(rest.startsWith(srv[0]+"_")){
                String tool=rest.substring(srv[0].length()+1);
                try{
                    String body="{\"jsonrpc\":\"2.0\",\"id\":3,"
                        +"\"method\":\"tools/call\",\"params\":{\"name\":"
                        +Json.q(tool)+",\"arguments\":"+jsonOf(args)+"}}";
                    String resp=httpPost(srv[1],"",body);
                    if(resp.contains("data:")){
                        String last="";
                        for(String ln:resp.split("\n"))
                            if(ln.trim().startsWith("data:"))
                                last=ln.trim().substring(5);
                        if(last.length()>0)resp=last;
                    }
                    Map<String,Object> root=Json.map(new Json.P(resp).val());
                    if(root.containsKey("error"))
                        return "错误："+jsonOf(root.get("error"));
                    Map<String,Object> result=Json.map(root.get("result"));
                    StringBuilder b=new StringBuilder();
                    for(Object o:Json.list(result.get("content"))){
                        String t=Json.str(Json.map(o),"text");
                        if(t.length()>0)b.append(t).append("\n");}
                    return b.length()>0?b.toString().trim():jsonOf(result);
                }catch(Exception e){
                    return "错误：外部 MCP 调用失败 "
                        +(e.getMessage()==null?e.toString():e.getMessage());
                }
            }
        }
        return "错误：找不到外部 MCP 服务器（工具 "+name+"）";
    }
}
