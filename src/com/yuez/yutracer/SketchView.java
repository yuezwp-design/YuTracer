package com.yuez.yutracer;
import android.content.Context;
import android.graphics.*;
import android.view.*;
// v2.7.5 YuPy sketch pad copy: freehand strokes, clear, bitmap export
class SketchView extends View {
    final java.util.ArrayList<Path> paths=new java.util.ArrayList<Path>();
    Path cur=null;
    final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    boolean dark=false;
    void setDark(boolean d){dark=d;
        paint.setColor(d?0xFFF2F5FA:0xFF1B2430);
        setBackgroundColor(d?0xFF171E29:0xFFFFFFFF);invalidate();}
    SketchView(Context c){super(c);
        paint.setColor(0xFF1B2430);paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(5f);paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
        setBackgroundColor(0xFFFFFFFF);}
    void clearSketch(){paths.clear();cur=null;invalidate();}
    protected void onDraw(Canvas cv){
        super.onDraw(cv);
        for(Path p:paths)cv.drawPath(p,paint);
        if(cur!=null)cv.drawPath(cur,paint);}
    public boolean onTouchEvent(MotionEvent e){
        float x=e.getX(),y=e.getY();
        if(e.getAction()==MotionEvent.ACTION_DOWN){
            cur=new Path();cur.moveTo(x,y);invalidate();return true;}
        if(e.getAction()==MotionEvent.ACTION_MOVE&&cur!=null){
            cur.lineTo(x,y);invalidate();return true;}
        if(e.getAction()==MotionEvent.ACTION_UP&&cur!=null){
            cur.lineTo(x,y);paths.add(cur);cur=null;invalidate();return true;}
        return super.onTouchEvent(e);}
    Bitmap bitmap(){
        int w=Math.max(1,getWidth()),h=Math.max(1,getHeight());
        Bitmap b=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
        Canvas cv=new Canvas(b);draw(cv);return b;}
}
