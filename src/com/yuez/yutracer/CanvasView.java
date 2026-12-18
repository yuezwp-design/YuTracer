package com.yuez.yutracer;
import android.content.Context;
import android.graphics.*;
import android.view.*;

// Packet Tracer-style workspace: white canvas, black cable lines,
// green/grey round link lights at link ends, Cisco-style device icons.
class CanvasView extends View {
    Project project; Engine engine;
    int selDev=-1, selLink=-1, linkFirst=-1, selNote=-1, pduFirst=-1, selShape=-1;
    boolean showPortLabels=true, showNameLabels=true, showModelLabels=true;
    float shapeX0,shapeY0,shapeX1,shapeY1; boolean shaping=false;
    String toolMode="select"; // select/inspect/delete/note/pdu (PT common tools)
    boolean showGrid=true; boolean compact=true;
    boolean envOn=false, envOk=true; float envX=0, envY=0; // simple-PDU envelope
    boolean linkMode=false;
    boolean placing=false; float ghostX=-1,ghostY=-1; // pending device placement
    int bg, workspace, grid, text, muted, border, accent, accentSoft; boolean dark;
    float scale=0.9f, offX=20, offY=20; float density=3f; boolean fitted=false;
    static final float ICON=108f; // standard device icon world size
    float iconSize(){return compact?82f:ICON;}
    protected void onSizeChanged(int w,int h,int ow,int oh){super.onSizeChanged(w,h,ow,oh);
        if(!fitted&&w>0){fitted=true;fitView();}}
    void fitView(){
        if(getWidth()==0)return;
        // v2.0 auto-fit: device bbox + label margins, fitted into the
        // usable rect (reserve right 56dp for zoom cluster, top 54dp
        // for 逻辑/物理 segment, bottom 34dp for coords) so nothing
        // hides under overlays on lab/project open or reset view.
        float minX=0,minY=0,maxX=800,maxY=640;
        if(project!=null&&!project.devices.isEmpty()){
            minX=1e9f;minY=1e9f;maxX=-1e9f;maxY=-1e9f;
            for(Device d:project.devices){minX=Math.min(minX,d.x);maxX=Math.max(maxX,d.x);
                minY=Math.min(minY,d.y);maxY=Math.max(maxY,d.y);}
            for(Note n:project.notes){minX=Math.min(minX,n.x);maxX=Math.max(maxX,n.x+n.w);
                minY=Math.min(minY,n.y);maxY=Math.max(maxY,n.y+n.height());}
            minX-=95;maxX+=95;minY-=80;maxY+=120;}
        float bw=Math.max(560,maxX-minX),bh=Math.max(620,maxY-minY);
        float cxw=(minX+maxX)/2,cyw=(minY+maxY)/2;
        minX=cxw-bw/2;minY=cyw-bh/2;
        float padL=10*density,padR=58*density,padT=56*density,padB=36*density;
        float uw=Math.max(120,getWidth()-padL-padR);
        float uh=Math.max(120,getHeight()-padT-padB);
        scale=Math.max(0.24f,Math.min(1.8f,Math.min(uw/bw,uh/bh)));
        offX=padL+(uw-bw*scale)/2-minX*scale;
        offY=padT+(uh-bh*scale)/2-minY*scale;
        invalidate();}
    interface Listener{void onSelect();void onChanged();void onLinkTap(Device d);void onOpen(Device d);
        void onToolTap(Device d,Link l,Note n,float wx,float wy);void onCoord(float wx,float wy);
        void onShape(String kind,float x,float y,float x2,float y2);
        void onPlaceTap(float wx,float wy);void onLongPress(Device d);
        void onOpenNote(Note n);void onLongPressNote(Note n);}
    Listener listener;
    ScaleGestureDetector scaler;
    float lastX,lastY,downX,downY; Device dragDev=null; Note dragNote=null; Note resizeNote=null; boolean moved=false, scaling=false;
    long lastTapTime=0; int lastTapDev=-1,lastTapNote=-1; long downTime=0; boolean longFired=false;
    final Runnable longPressRun=new Runnable(){public void run(){
        if(moved||scaling||longFired||placing||linkMode)return;
        Device ld=hitDevice(downX,downY);
        if(ld!=null){longFired=true;selDev=ld.id;selLink=-1;selNote=-1;selShape=-1;
            invalidate();if(listener!=null)listener.onLongPress(ld);return;}
        Note ln=hitNote(downX,downY);
        if(ln!=null){longFired=true;selNote=ln.id;selDev=-1;selLink=-1;selShape=-1;
            invalidate();if(listener!=null)listener.onLongPressNote(ln);}}};

    final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    final Paint gridPaint=new Paint(Paint.ANTI_ALIAS_FLAG);
    final RectF tmpRect=new RectF();final Path tmpPath=new Path();
    final java.util.HashMap<String,Bitmap> iconCache=new java.util.HashMap<String,Bitmap>();
    float[] gridPts=new float[0];
    VelocityTracker velocity;float flingVx=0,flingVy=0;boolean flinging=false;
    final Runnable flingStep=new Runnable(){public void run(){
        if(!flinging)return;
        offX+=flingVx;offY+=flingVy;flingVx*=0.92f;flingVy*=0.92f;
        invalidate();
        if(Math.hypot(flingVx,flingVy)>0.6f)postDelayed(this,16);
        else flinging=false;}};
    CanvasView(Context c){super(c);
        setLayerType(LAYER_TYPE_HARDWARE,null);
        scaler=new ScaleGestureDetector(c,new ScaleGestureDetector.SimpleOnScaleGestureListener(){
            public boolean onScale(ScaleGestureDetector d){
                float ns=Math.max(0.35f,Math.min(2.8f,scale*d.getScaleFactor()));
                float fx=d.getFocusX(),fy=d.getFocusY();
                offX=fx-(fx-offX)*(ns/scale);offY=fy-(fy-offY)*(ns/scale);scale=ns;scaling=true;invalidate();return true;}
        });}
    float wx(float sx){return (sx-offX)/scale;}
    float wy(float sy){return (sy-offY)/scale;}
    float sx(float x){return x*scale+offX;}
    float sy(float y){return y*scale+offY;}

    protected void onDraw(Canvas cv){
        super.onDraw(cv);cv.drawColor(workspace);
        Paint p=paint;p.setPathEffect(null);p.clearShadowLayer();
        p.setFakeBoldText(false);
        if(showGrid){
        float step=Math.max(28f,44*scale);
        float startX=offX%step,startY=offY%step;
        if(startX<0)startX+=step;if(startY<0)startY+=step;
        int cols=(int)(getWidth()/step)+2,rows=(int)(getHeight()/step)+2;
        if(gridPts.length<cols*rows*2)gridPts=new float[cols*rows*2];
        int gi=0;
        for(int i=0;i<cols;i++)for(int j=0;j<rows;j++){
            gridPts[gi++]=startX+i*step;gridPts[gi++]=startY+j*step;}
        gridPaint.setStyle(Paint.Style.FILL);gridPaint.setColor(grid);
        gridPaint.setStrokeWidth(3.2f);gridPaint.setStrokeCap(Paint.Cap.ROUND);
        cv.drawPoints(gridPts,0,gi,gridPaint);}
        if(project==null)return;
        for(Shape sh:project.shapes)drawShape(cv,sh,p);
        if(shaping)drawShapeGeom(cv,toolMode,shapeX0,shapeY0,shapeX1,shapeY1,p,true);
        for(Link l:project.links)drawLink(cv,l,p);
        for(Device d:project.devices)drawDevice(cv,d,p);
        for(Note n:project.notes)drawNote(cv,n,p); // notes above devices/selection
        if(pduFirst>=0){Device d=project.dev(pduFirst);
            if(d!=null){p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2.4f*density);
                p.setColor(0xFFF5A623);p.setPathEffect(null);
                cv.drawCircle(sx(d.x),sy(d.y),(iconSize()/2+14)*scale,p);}}
        if(placing&&ghostX>=0){ // placement ghost follows the finger
            p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2.2f*density);p.setColor(accent);
            p.setPathEffect(new DashPathEffect(new float[]{9,7},0));
            cv.drawCircle(ghostX,ghostY,(iconSize()/2+10)*scale,p);p.setPathEffect(null);
            p.setStyle(Paint.Style.FILL);
            cv.drawCircle(ghostX,ghostY,3.5f*density,p);}
        if(envOn)drawEnvelope(cv,sx(envX),sy(envY));
        if(linkMode&&linkFirst>=0){Device d=project.dev(linkFirst);
            if(d!=null){p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2.2f*density);p.setColor(accent);
                p.setPathEffect(new DashPathEffect(new float[]{9,7},0));
                cv.drawCircle(sx(d.x),sy(d.y),(iconSize()/2+12)*scale,p);p.setPathEffect(null);}}
    }
    static String cableName(String c){
        if("straight".equals(c))return "直通线";if("cross".equals(c))return "交叉线";
        if("fiber".equals(c))return "光纤";if("serial".equals(c))return "串行线";
        if("console".equals(c))return "Console 线";return c;}
    static float noteH(Note n){return n.height();}
    void drawNote(Canvas cv,Note n,Paint p){
        float x=sx(n.x),y=sy(n.y);
        float w=n.w*scale,h=noteH(n)*scale;
        float r=10*scale,fold=10*scale;
        // soft, small shadow
        p.setStyle(Paint.Style.FILL);p.setColor(dark?0x30000000:0x1A000000);
        p.setPathEffect(null);
        cv.drawRoundRect(new RectF(x+1.5f*scale,y+3*scale,x+w+1.5f*scale,y+h+3*scale),r,r,p);
        // sticky body, small folded bottom-right corner
        Path body=new Path();
        body.moveTo(x+r,y);body.lineTo(x+w-r,y);
        body.quadTo(x+w,y,x+w,y+r);body.lineTo(x+w,y+h-fold);
        body.lineTo(x+w-fold,y+h);body.lineTo(x+r,y+h);
        body.quadTo(x,y+h,x,y+h-r);body.lineTo(x,y+r);
        body.quadTo(x,y,x+r,y);body.close();
        p.setColor(n.id==selNote?(dark?0xFFF7E8B8:0xFFFFF0B8)
                                 :(dark?0xFFF3E5B4:0xFFFFF6D6));
        cv.drawPath(body,p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth((n.id==selNote?1.6f:1f)*density);
        p.setColor(n.id==selNote?accent:0xFFE0CD8F);
        cv.drawPath(body,p);
        Path fl=new Path();
        fl.moveTo(x+w-fold,y+h);fl.lineTo(x+w,y+h-fold);fl.lineTo(x+w-fold,y+h-fold);fl.close();
        p.setStyle(Paint.Style.FILL);p.setColor(0xFFEAD9A0);cv.drawPath(fl,p);
        // text with comfortable padding
        p.setStyle(Paint.Style.FILL);p.setColor(0xFF5A4A16);
        p.setTextSize(13.5f*n.scaleF*scale);p.setTextAlign(Paint.Align.LEFT);
        java.util.ArrayList<String> lines=n.lines();
        float ty=y+(11+13.5f*n.scaleF)*scale;
        for(String ln:lines){cv.drawText(ln,x+11*scale,ty,p);
            ty+=18*n.scaleF*scale;}
        if(n.id==selNote){ // resize handle (drag to scale)
            float hx=x+w,hy=y+h;
            p.setColor(0xFFFFFFFF);
            cv.drawCircle(hx,hy,7*density,p);
            p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.6f*density);
            p.setColor(accent);cv.drawCircle(hx,hy,7*density,p);
            p.setStyle(Paint.Style.FILL);
            cv.drawCircle(hx,hy,2.2f*density,p);}
    }
    void drawEnvelope(Canvas cv,float x,float y){
        float w=22*density,h=15*density; // v2.0 small PT envelope
        Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.FILL);p.setColor(0x33000000);
        cv.drawRoundRect(new RectF(x-w/2+2,y-h/2+3,x+w/2+2,y+h/2+3),4*density,4*density,p);
        p.setColor(0xFFFFFFFF);
        cv.drawRoundRect(new RectF(x-w/2,y-h/2,x+w/2,y+h/2),4*density,4*density,p);
        p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.8f*density);
        p.setColor(envOk?0xFF1E7A46:0xFFB42318);
        cv.drawRoundRect(new RectF(x-w/2,y-h/2,x+w/2,y+h/2),4*density,4*density,p);
        cv.drawLine(x-w/2,y-h/2,x,y+h*0.18f,p);
        cv.drawLine(x+w/2,y-h/2,x,y+h*0.18f,p);
    }
    Note hitNote(float x,float y){
        if(project==null)return null;float px=wx(x),py=wy(y);
        float pad=TouchMath.padWorld(scale,density);
        Note best=null;double bd=1e18;
        for(int i=project.notes.size()-1;i>=0;i--){Note n=project.notes.get(i);
            if(px>=n.x-pad&&px<=n.x+n.w+pad&&py>=n.y-pad
                    &&py<=n.y+noteH(n)+pad){
                double dd=Math.hypot(px-(n.x+n.w/2),py-(n.y+noteH(n)/2));
                if(dd<bd){bd=dd;best=n;}}}
        return best;
    }
    void drawLink(Canvas cv,Link l,Paint p){
        Device a=project.dev(l.aDev),b=project.dev(l.bDev);if(a==null||b==null)return;
        boolean up=engine.linkUp(l);
        float ax=sx(a.x),ay=sy(a.y),bx=sx(b.x),by=sy(b.y);
        if(l.id==selLink){ // selection underlay
            p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(4.5f*density);p.setColor(accentSoft);
            p.setPathEffect(null);cv.drawLine(ax,ay,bx,by,p);}
        // PT cable colours: straight solid black, crossover dashed, fibre orange
        p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.7f*density);
        p.setColor("fiber".equals(l.cable)?0xFFE8821E
            :"serial".equals(l.cable)?0xFFD32F2F
            :"console".equals(l.cable)?0xFF7FB3D5
            :(dark?0xFFC9D2DC:0xFF1A1A1A));
        if("cross".equals(l.cable))p.setPathEffect(new DashPathEffect(new float[]{11,7},0));
        else p.setPathEffect(null);
        cv.drawLine(ax,ay,bx,by,p);p.setPathEffect(null);
        // round link lights at both ends (desktop PT): green up, grey down
        float dx=bx-ax,dy=by-ay,len=(float)Math.hypot(dx,dy);
        float off=(iconSize()/2+4)*scale;
        if(len>off*2+18){
            float ux=dx/len,uy=dy/len;
            portDot(cv,ax+ux*off,ay+uy*off,up);
            portDot(cv,bx-ux*off,by-uy*off,up);
            // PT port labels near each end (Fa0/1, Gig0/0 ...)
            p.setStyle(Paint.Style.FILL);p.setColor(dark?0xFFB9C6D4:0xFF333333);
            p.setTextSize(13*scale);p.setTextAlign(Paint.Align.CENTER);
            // v2.0: stagger labels on opposite sides of the link; on
            // short links pull them toward the thirds and drop the
            // second label if they would still collide.
            // port labels slide along the cable until clear of both
            // device label boxes (model/name/IP under the icon);
            // short links show one end only, tiny zoom hides them.
            float perp=24*scale;
            float along1=off+30*scale,along2=off+30*scale;
            float lx1=0,ly1=0,lx2=0,ly2=0;
            for(int k=0;k<8;k++){lx1=ax+ux*along1-uy*perp;ly1=ay+uy*along1+ux*perp;
                if(!inLabelBox(lx1,ly1,ax,ay)||along1>len*0.46f)break;
                along1+=20*scale;}
            for(int k=0;k<8;k++){lx2=bx-ux*along2+uy*perp;ly2=by-uy*along2-ux*perp;
                if(!inLabelBox(lx2,ly2,bx,by)||along2>len*0.46f)break;
                along2+=20*scale;}
            if(showPortLabels&&(l.id==selLink||scale>=(project!=null&&project.devices.size()>=8?1.25f:0.42f))){
                p.setShadowLayer(3*scale,0,0,dark?0xFF161C22:0xFFFFFFFF);
                cv.drawText(Cli.shortIf(l.aIf),lx1,ly1,p);
                if(len>200*scale&&Math.hypot(lx2-lx1,ly2-ly1)>58*scale)
                    cv.drawText(Cli.shortIf(l.bIf),lx2,ly2,p);
                p.clearShadowLayer();}
        }
        if(l.id==selLink){p.setStyle(Paint.Style.FILL);p.setColor(text);
            p.setTextSize(15*scale);p.setTextAlign(Paint.Align.CENTER);p.setFakeBoldText(true);
            String cn=cableName(l.cable);
            String label=cn+"  "+Cli.shortIf(l.aIf)+" - "+Cli.shortIf(l.bIf);
            float mx=(ax+bx)/2,my=(ay+by)/2-14*density;
            float tw=p.measureText(label);
            Paint bgP=new Paint(Paint.ANTI_ALIAS_FLAG);bgP.setColor(dark?0xE61A2027:0xE6FFFFFF);
            cv.drawRoundRect(new RectF(mx-tw/2-8*density,my-15*density,mx+tw/2+8*density,my+6*density),
                6*density,6*density,bgP);
            cv.drawText(label,mx,my,p);p.setFakeBoldText(false);}
    }
    // ~7dp round dot with white ring: green when link up, grey when
    // down (wrong cable / shutdown / not negotiated, per engine).
    void portDot(Canvas cv,float x,float y,boolean up){
        Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.FILL);
        p.setColor(dark?0xFF151D26:0xFFFFFFFF);
        cv.drawCircle(x,y,4.2f*density,p);
        p.setColor(up?0xFF1E7A46:0xFF64748C);
        cv.drawCircle(x,y,3f*density,p);
    }
    boolean inLabelBox(float x,float y,float cx,float cy){
        float half=iconSize()/2*scale;
        return Math.abs(x-cx)<62*scale&&y>cy+half-6*scale
            &&y<cy+half+66*scale;}
    void drawDevice(Canvas cv,Device d,Paint p){
        float cx=sx(d.x),cy=sy(d.y);
        boolean sel=d.id==selDev;
        float half=iconSize()/2*scale;
        if(sel){ // PT-style dashed selection box around icon + label
            p.setStyle(Paint.Style.FILL);p.setColor(accentSoft);
            RectF box=new RectF(cx-half-9*scale,cy-half-7*scale,cx+half+9*scale,cy+half+(compact?60:72)*scale);
            cv.drawRoundRect(box,8*scale,8*scale,p);
            p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.8f*density);p.setColor(accent);
            p.setPathEffect(new DashPathEffect(new float[]{8,6},0));
            cv.drawRoundRect(box,8*scale,8*scale,p);p.setPathEffect(null);
        }
        int px=Math.max(24,Math.round(iconSize()*scale/8f)*8);
        String key=d.type+"_"+(dark?1:0)+"_"+px;
        Bitmap bmp=iconCache.get(key);
        if(bmp==null){
            bmp=Bitmap.createBitmap(px,px,Bitmap.Config.ARGB_8888);
            Icons.draw(new Canvas(bmp),d.type,px/2f,px/2f,px*0.96f,dark);
            if(iconCache.size()>40)iconCache.clear();
            iconCache.put(key,bmp);
        }
        float isz=iconSize()*scale;
        tmpRect.set(cx-isz/2,cy-isz/2,cx+isz/2,cy+isz/2);
        p.setStyle(Paint.Style.FILL);
        cv.drawBitmap(bmp,null,tmpRect,p);
        // Labels below icon, one line each with real line-height. Sizes are
        // in world units (x scale) like the offsets -- density-sized text
        // here overlapped model/name/IP in v1.2.0 device screenshot.
        p.setStyle(Paint.Style.FILL);p.setTextAlign(Paint.Align.CENTER);
        p.setShadowLayer(2.5f*scale,0,0,dark?0xFF161C22:0xFFF2F4F7);
        // label避让: model/name/IP stacked with real gaps; at small
        // zoom hide secondary model/IP, keep the name only.
        boolean secondary=scale>=(project!=null&&project.devices.size()>=8?1.18f:0.55f)||sel;
        float ly=cy+half+(compact?30:33)*scale;
        if(showModelLabels&&secondary){p.setColor(muted);p.setTextSize((compact?12:14)*scale);
            cv.drawText(d.model(),cx,ly,p);ly+=(compact?20:23)*scale;}
        if(showNameLabels&&(scale>=0.38f||sel)){p.setColor(text);p.setTextSize((compact?15:17)*scale);p.setFakeBoldText(true);
            cv.drawText(d.name,cx,ly,p);p.setFakeBoldText(false);ly+=(compact?19:22)*scale;}
        Iface f=d.firstIpIface();
        if(f!=null&&d.isEnd()&&secondary){p.setColor(muted);p.setTextSize((compact?11:13)*scale);
            cv.drawText(f.ip,cx,ly,p);}
        p.clearShadowLayer();
    }
    void drawShape(Canvas cv,Shape sh,Paint p){
        drawShapeGeom(cv,sh.kind,sh.x,sh.y,sh.x2,sh.y2,p,sh.id==selShape);}
    void drawShapeGeom(Canvas cv,String kind,float x,float y,float x2,float y2,Paint p,boolean sel){
        float ax=sx(Math.min(x,x2)),ay=sy(Math.min(y,y2));
        float bx=sx(Math.max(x,x2)),by=sy(Math.max(y,y2));
        p.setStyle(Paint.Style.STROKE);p.setStrokeWidth((sel?2.6f:1.8f)*density);
        p.setColor(sel?accent:(dark?0xFF9FB4C8:0xFF44586B));
        p.setPathEffect(sel?new DashPathEffect(new float[]{8,6},0):null);
        if("line".equals(kind))cv.drawLine(sx(x),sy(y),sx(x2),sy(y2),p);
        else if("ellipse".equals(kind))cv.drawOval(new RectF(ax,ay,bx,by),p);
        else cv.drawRect(new RectF(ax,ay,bx,by),p);
        p.setPathEffect(null);
    }
    Shape hitShape(float x,float y){
        if(project==null)return null;float px=wx(x),py=wy(y);
        float pad=TouchMath.padWorld(scale,density);
        Shape best=null;double bd=1e18;
        for(int i=project.shapes.size()-1;i>=0;i--){Shape sh=project.shapes.get(i);
            double dd;
            if("line".equals(sh.kind)){
                dd=distSeg(px,py,sh.x,sh.y,sh.x2,sh.y2);
                if(dd>=Math.max(16/scale+6,pad))continue;}
            else if(px>=Math.min(sh.x,sh.x2)-pad&&px<=Math.max(sh.x,sh.x2)+pad
                &&py>=Math.min(sh.y,sh.y2)-pad&&py<=Math.max(sh.y,sh.y2)+pad)
                dd=Math.hypot(px-(sh.x+sh.x2)/2,py-(sh.y+sh.y2)/2);
            else continue;
            if(dd<bd){bd=dd;best=sh;}}
        return best;
    }
    boolean isShapeTool(){return toolMode.equals("line")||toolMode.equals("rect")
        ||toolMode.equals("ellipse");}
    Device hitDevice(float x,float y){
        if(project==null)return null;
        float px=wx(x),py=wy(y);
        float hw=TouchMath.deviceHalfW(scale,density);
        float hh=TouchMath.deviceHalfH(scale,density);
        Device best=null;double bd=1e18;
        for(int i=project.devices.size()-1;i>=0;i--){Device d=project.devices.get(i);
            float dx=Math.abs(px-d.x),dy=Math.abs(py-d.y);
            if(dx<hw&&dy<hh){
                // nearest centre wins in dense areas; selected device
                // gets a small tie-break so re-tapping it is stable
                double dd=Math.hypot((px-d.x)/hw,(py-d.y)/hh)
                    -(d.id==selDev?0.08:0);
                if(dd<bd){bd=dd;best=d;}}}
        return best;
    }
    Link hitLink(float x,float y){
        if(project==null)return null;float px=wx(x),py=wy(y);Link best=null;double bd=TouchMath.linkRadiusWorld(scale,density);
        for(Link l:project.links){Device a=project.dev(l.aDev),b=project.dev(l.bDev);if(a==null||b==null)continue;
            double dist=distSeg(px,py,a.x,a.y,b.x,b.y);if(dist<bd){bd=dist;best=l;}}
        return best;
    }
    static double distSeg(double px,double py,double ax,double ay,double bx,double by){
        double dx=bx-ax,dy=by-ay;double t=dx*dx+dy*dy==0?0:((px-ax)*dx+(py-ay)*dy)/(dx*dx+dy*dy);
        t=Math.max(0,Math.min(1,t));double cx=ax+t*dx,cy=ay+t*dy;return Math.hypot(px-cx,py-cy);}
    public boolean onTouchEvent(MotionEvent e){
        scaler.onTouchEvent(e);
        if(velocity==null)velocity=VelocityTracker.obtain();
        velocity.addMovement(e);
        switch(e.getActionMasked()){
            case MotionEvent.ACTION_DOWN:
                flinging=false;removeCallbacks(flingStep);
                if(placing){ghostX=e.getX();ghostY=e.getY();invalidate();}
                if(listener!=null)listener.onCoord(wx(e.getX()),wy(e.getY()));
                lastX=downX=e.getX();lastY=downY=e.getY();moved=false;scaling=false;downTime=System.currentTimeMillis();longFired=false;
                boolean selecting=!placing&&!linkMode&&(toolMode.equals("select")||toolMode.equals("move"));
                if(!placing&&!linkMode&&isShapeTool()){shaping=true;
                    shapeX0=shapeX1=wx(e.getX());shapeY0=shapeY1=wy(e.getY());}
                resizeNote=null;
                if(selecting&&selNote>=0&&project!=null){
                    Note sn=project.note(selNote);
                    if(sn!=null&&Math.hypot(e.getX()-sx(sn.x+sn.w),
                            e.getY()-sy(sn.y+sn.height()))<22*density)
                        resizeNote=sn;}
                removeCallbacks(longPressRun);
                if(selecting)postDelayed(longPressRun,500);
                dragDev=(selecting&&resizeNote==null)?hitDevice(e.getX(),e.getY()):null;
                dragNote=(selecting&&dragDev==null&&resizeNote==null)
                    ?hitNote(e.getX(),e.getY()):null;
                return true;
            case MotionEvent.ACTION_MOVE:
                if(listener!=null)listener.onCoord(wx(e.getX()),wy(e.getY()));
                if(e.getPointerCount()>1){scaling=true;return true;}
                float dx=e.getX()-lastX,dy=e.getY()-lastY;lastX=e.getX();lastY=e.getY();
                if(placing){ghostX=e.getX();ghostY=e.getY();invalidate();return true;}
                if(Math.hypot(e.getX()-downX,e.getY()-downY)>14){moved=true;
                    removeCallbacks(longPressRun);}
                if(!moved&&!longFired&&!placing&&!linkMode
                    &&System.currentTimeMillis()-downTime>550){
                    Device ld=hitDevice(downX,downY);
                    if(ld!=null){longFired=true;selDev=ld.id;selLink=-1;selNote=-1;selShape=-1;
                        invalidate();if(listener!=null)listener.onLongPress(ld);return true;}
                    Note ln=hitNote(downX,downY);
                    if(ln!=null){longFired=true;selNote=ln.id;selDev=-1;selLink=-1;selShape=-1;
                        invalidate();if(listener!=null)listener.onLongPressNote(ln);return true;}}
                if(shaping){shapeX1=wx(e.getX());shapeY1=wy(e.getY());invalidate();}
                else if(moved&&!scaling){
                    if(resizeNote!=null){
                        float nw=Math.max(84,Math.min(280,wx(e.getX())-resizeNote.x));
                        float ratio=nw/resizeNote.w;
                        resizeNote.w=nw;
                        resizeNote.scaleF=Math.max(0.75f,Math.min(1.8f,
                            resizeNote.scaleF*(0.65f+0.35f*ratio)));}
                    else if(dragDev!=null){dragDev.x+=dx/scale;dragDev.y+=dy/scale;}
                    else if(dragNote!=null){dragNote.x+=dx/scale;dragNote.y+=dy/scale;}
                    else{offX+=dx;offY+=dy;}
                    invalidate();}
                return true;
            case MotionEvent.ACTION_CANCEL:
                removeCallbacks(longPressRun);
                dragDev=null;dragNote=null;resizeNote=null;shaping=false;return true;
            case MotionEvent.ACTION_UP:
                removeCallbacks(longPressRun);
                if(placing){ghostX=-1;ghostY=-1;invalidate();
                    if(!scaling&&listener!=null)listener.onPlaceTap(wx(e.getX()),wy(e.getY()));
                    dragDev=null;dragNote=null;resizeNote=null;return true;}
                if(shaping){shaping=false;
                    if(Math.hypot(shapeX1-shapeX0,shapeY1-shapeY0)>24&&listener!=null)
                        listener.onShape(toolMode,shapeX0,shapeY0,shapeX1,shapeY1);
                    invalidate();dragDev=null;dragNote=null;resizeNote=null;return true;}
                if(!moved&&!scaling&&!longFired){
                    Device d=hitDevice(e.getX(),e.getY());
                    if(!linkMode&&!toolMode.equals("select")){
                        if(listener!=null)listener.onToolTap(d,d==null?hitLink(e.getX(),e.getY()):null,
                            d==null?hitNote(e.getX(),e.getY()):null,wx(e.getX()),wy(e.getY()));}
                    else if(linkMode){if(d!=null&&listener!=null)listener.onLinkTap(d);}
                    else if(d!=null){
                        long now=System.currentTimeMillis();
                        boolean dbl=d.id==lastTapDev&&now-lastTapTime<380;
                        lastTapTime=now;lastTapDev=d.id;
                        selDev=d.id;selLink=-1;selNote=-1;selShape=-1;
                        if(listener!=null){listener.onSelect();if(dbl)listener.onOpen(d);}}
                    else{Note nt=hitNote(e.getX(),e.getY());
                        if(nt!=null){long now=System.currentTimeMillis();
                            boolean dbl=nt.id==lastTapNote&&now-lastTapTime<380;
                            lastTapTime=now;lastTapNote=nt.id;
                            selNote=nt.id;selDev=-1;selLink=-1;selShape=-1;lastTapDev=-1;
                            if(dbl&&listener!=null)listener.onOpenNote(nt);}
                        else{Link l=hitLink(e.getX(),e.getY());
                            Shape sh=l==null?hitShape(e.getX(),e.getY()):null;
                            selLink=l!=null?l.id:-1;selDev=-1;selNote=-1;
                            selShape=sh!=null?sh.id:-1;lastTapDev=-1;}
                        if(listener!=null)listener.onSelect();}
                    invalidate();
                } else if((dragDev!=null||dragNote!=null||resizeNote!=null)&&listener!=null)listener.onChanged();
                else if(moved&&!scaling&&dragDev==null&&dragNote==null&&velocity!=null){
                    velocity.computeCurrentVelocity(16);
                    flingVx=velocity.getXVelocity();flingVy=velocity.getYVelocity();
                    if(Math.hypot(flingVx,flingVy)>6f){flinging=true;post(flingStep);}
                }
                dragDev=null;dragNote=null;resizeNote=null;return true;
        }
        return true;
    }
}
