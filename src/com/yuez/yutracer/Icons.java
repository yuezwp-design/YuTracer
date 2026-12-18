package com.yuez.yutracer;
import android.content.Context;
import android.graphics.*;
import android.view.View;

// Hand-drawn Cisco Packet Tracer-style topology icons (vector paths, no copied assets).
// size = full icon box in px; icon is centred on (cx,cy).
class Icons {
    static float density=2f; // px per dp, for icon optical sizing
    static final int GREEN=0xFF2FA84F, ORANGE=0xFFE8821E;

    static Paint fill(int c){Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);p.setStyle(Paint.Style.FILL);p.setColor(c);return p;}
    static Paint stroke(int c,float w){Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);p.setStyle(Paint.Style.STROKE);
        p.setColor(c);p.setStrokeWidth(w);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);return p;}
    static Paint grad(float cx,float cy,float u,int top,int bot){
        Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);p.setStyle(Paint.Style.FILL);
        p.setShader(new LinearGradient(cx,cy-u,cx,cy+u,top,bot,Shader.TileMode.CLAMP));return p;}

    // thick white arrow from (x1,y1) to (x2,y2)
    static void arrow(Canvas cv,float x1,float y1,float x2,float y2,float w,int color){
        Paint p=stroke(color,w);
        double ang=Math.atan2(y2-y1,x2-x1);
        float hl=w*1.9f;
        float bx=x2-(float)Math.cos(ang)*hl*0.72f, by=y2-(float)Math.sin(ang)*hl*0.72f;
        cv.drawLine(x1,y1,bx,by,p);
        Path head=new Path();
        head.moveTo(x2,y2);
        head.lineTo(x2-(float)Math.cos(ang-0.62)*hl,y2-(float)Math.sin(ang-0.62)*hl);
        head.lineTo(x2-(float)Math.cos(ang+0.62)*hl,y2-(float)Math.sin(ang+0.62)*hl);
        head.close();cv.drawPath(head,fill(color));
    }
    static void shadow(Canvas cv,float cx,float cy,float u){
        // under the icon body only; labels start below cy+u, never crossed
        Paint p=fill(0x1A000000);
        cv.drawOval(new RectF(cx-u*0.80f,cy+u*0.60f,cx+u*0.80f,cy+u*0.80f),p);
    }

    // PT blue-grey palette from Yue's screenshots: light steel-blue tops,
    // mid-blue bodies, deep blue-grey edges, white glyphs, soft shadow.
    static final int PT_TOP=0xFFA8C6E0, PT_MID=0xFF6E9CC4, PT_BOT=0xFF3E6E9E, PT_EDGE=0xFF2A4E6E;
    static final int PT_TOP_D=0xFF8FB4D6, PT_BOT_D=0xFF4A7CA8;
    static void gloss(Canvas cv,float cx,float cy,float w,float h){
        Paint p=fill(0x30FFFFFF);
        cv.drawOval(new RectF(cx-w,cy-h,cx+w*0.35f,cy+h*0.25f),p);
    }
    static void draw(Canvas cv,DevType t,float cx,float cy,float size,boolean dark){
        float u=size/2f;
        int top=dark?PT_TOP_D:PT_TOP, bot=dark?PT_BOT_D:PT_BOT;
        int edge=dark?0xFF7FA8C9:PT_EDGE;
        shadow(cv,cx,cy,u);
        switch(t){
        case ROUTER: {
            // PT 2811: flat cylinder disc, wider than tall, light top face
            // with four small white directional arrows, darker side wall.
            float w=u*0.98f, topH=u*0.42f, wall=u*0.34f;
            float topCy=cy-u*0.18f;
            // side wall
            Path wallP=new Path();
            wallP.moveTo(cx-w,topCy);
            wallP.lineTo(cx-w,topCy+wall);
            wallP.arcTo(new RectF(cx-w,topCy+wall-topH,cx+w,topCy+wall+topH),180,-180,false);
            wallP.lineTo(cx+w,topCy);
            wallP.arcTo(new RectF(cx-w,topCy-topH,cx+w,topCy+topH),0,180,false);
            wallP.close();
            cv.drawPath(wallP,grad(cx,cy,u,PT_MID,bot));
            cv.drawPath(wallP,stroke(edge,Math.max(1.2f,u*0.035f)));
            // top face
            RectF topFace=new RectF(cx-w,topCy-topH,cx+w,topCy+topH);
            cv.drawOval(topFace,grad(cx,topCy,u,0xFFC4DAEE,top));
            cv.drawOval(topFace,stroke(edge,Math.max(1.2f,u*0.035f)));
            gloss(cv,cx-u*0.25f,topCy-u*0.12f,u*0.55f,u*0.20f);
            // four arrows on the top face (flattened by perspective)
            float aw=u*0.13f, ox=u*0.30f, oy=u*0.16f, lx=u*0.52f, ly=u*0.24f;
            arrow(cv,cx-lx,topCy-oy,cx+lx,topCy-oy,aw,0xFF3E6E9E);
            arrow(cv,cx+lx,topCy+oy,cx-lx,topCy+oy,aw,0xFF3E6E9E);
            arrow(cv,cx-ox,topCy+ly,cx-ox,topCy-ly,aw,0xFF2A4E6E);
            arrow(cv,cx+ox,topCy-ly,cx+ox,topCy+ly,aw,0xFF2A4E6E);
            // front LEDs on the wall
            for(int i=0;i<3;i++)
                cv.drawCircle(cx-u*0.30f+i*u*0.30f,topCy+wall+u*0.10f,u*0.05f,fill(GREEN));
            break; }
        case SWITCH: case HUB: {
            // PT 2960-24TT: flat blue slab, thin front face, pale top face.
            boolean hub=t==DevType.HUB;
            float w2=hub?u*0.86f:u*1.0f, h=hub?u*0.30f:u*0.38f, topOff=u*0.26f;
            float topY=cy-u*0.34f;
            Path topFace=new Path();
            topFace.moveTo(cx-w2,topY+topOff);topFace.lineTo(cx-w2+u*0.30f,topY);
            topFace.lineTo(cx+w2,topY);topFace.lineTo(cx+w2-u*0.30f,topY+topOff);topFace.close();
            cv.drawPath(topFace,grad(cx,topY,u,0xFFC4DAEE,top));
            cv.drawPath(topFace,stroke(edge,Math.max(1.2f,u*0.035f)));
            gloss(cv,cx-u*0.3f,topY+u*0.08f,u*0.6f,u*0.10f);
            // right side face
            Path side=new Path();
            side.moveTo(cx+w2-u*0.30f,topY+topOff);side.lineTo(cx+w2,topY);
            side.lineTo(cx+w2,topY+h+topOff);side.lineTo(cx+w2-u*0.30f,topY+h+topOff);side.close();
            cv.drawPath(side,fill(PT_MID));
            cv.drawPath(side,stroke(edge,Math.max(1.2f,u*0.035f)));
            // front face
            RectF front=new RectF(cx-w2,topY+topOff,cx+w2-u*0.30f,topY+topOff+h);
            cv.drawRect(front,grad(cx,cy,u,PT_MID,bot));
            cv.drawRect(front,stroke(edge,Math.max(1.2f,u*0.035f)));
            float fy=topY+topOff+h/2;
            if(hub){
                int n=6;float pw=u*0.20f,gap=((w2*2-u*0.30f)-n*pw)/(n+1);
                for(int i=0;i<n;i++){float x=cx-w2+gap+i*(pw+gap);
                    cv.drawRect(new RectF(x,fy-u*0.11f,x+pw,fy+u*0.11f),fill(0xFF16324E));
                    cv.drawCircle(x+pw/2,fy-u*0.22f,Math.max(1.6f,u*0.06f),fill(GREEN));}
            }else{
                float aw=u*0.10f;
                arrow(cv,cx-u*0.72f,fy-u*0.09f,cx+u*0.18f,fy-u*0.09f,aw,0xFF16406B);
                arrow(cv,cx+u*0.18f,fy+u*0.12f,cx-u*0.72f,fy+u*0.12f,aw,0xE616406B);
                for(int i=0;i<3;i++)
                    cv.drawCircle(cx+u*0.34f+i*u*0.16f,fy,Math.max(1.6f,u*0.06f),fill(GREEN));
            }
            break; }
        case PC: {
            // PT PC-PT: blue-grey monitor, pale blue screen, small stand.
            float w2=u*0.82f,h=u*0.60f;
            RectF bezel=new RectF(cx-w2,cy-h,cx+w2,cy+h*0.66f);
            cv.drawRoundRect(bezel,u*0.07f,u*0.07f,grad(cx,cy,u,top,PT_MID));
            cv.drawRoundRect(bezel,u*0.07f,u*0.07f,stroke(edge,Math.max(1.2f,u*0.04f)));
            RectF scr=new RectF(cx-w2+u*0.10f,cy-h+u*0.10f,cx+w2-u*0.10f,cy+h*0.66f-u*0.16f);
            cv.drawRect(scr,grad(cx,cy,u,0xFFD9ECFA,0xFF7FB3D5));
            Path shine=new Path();
            shine.moveTo(scr.left,scr.bottom);shine.lineTo(scr.left+u*0.55f,scr.top);
            shine.lineTo(scr.left+u*0.95f,scr.top);shine.lineTo(scr.left+u*0.40f,scr.bottom);shine.close();
            cv.save();cv.clipRect(scr);cv.drawPath(shine,fill(0x40FFFFFF));cv.restore();
            cv.drawCircle(cx,cy+h*0.66f-u*0.08f,u*0.045f,fill(GREEN));
            cv.drawRect(new RectF(cx-u*0.10f,cy+h*0.66f,cx+u*0.10f,cy+h*0.92f),fill(PT_MID));
            cv.drawRoundRect(new RectF(cx-u*0.44f,cy+h*0.92f,cx+u*0.44f,cy+h*1.08f),
                u*0.05f,u*0.05f,grad(cx,cy,u,PT_MID,bot));
            cv.drawRoundRect(new RectF(cx-u*0.44f,cy+h*0.92f,cx+u*0.44f,cy+h*1.08f),
                u*0.05f,u*0.05f,stroke(edge,Math.max(1f,u*0.03f)));
            break; }
        case LAPTOP: {
            float w2=u*0.78f,h=u*0.56f;
            RectF bezel=new RectF(cx-w2,cy-h-u*0.12f,cx+w2,cy+h*0.58f);
            cv.drawRoundRect(bezel,u*0.07f,u*0.07f,grad(cx,cy,u,top,PT_MID));
            cv.drawRoundRect(bezel,u*0.07f,u*0.07f,stroke(edge,Math.max(1.2f,u*0.04f)));
            RectF scr=new RectF(cx-w2+u*0.10f,cy-h-u*0.02f,cx+w2-u*0.10f,cy+h*0.58f-u*0.10f);
            cv.drawRect(scr,grad(cx,cy,u,0xFFD9ECFA,0xFF7FB3D5));
            Path shine=new Path();
            shine.moveTo(scr.left,scr.bottom);shine.lineTo(scr.left+u*0.45f,scr.top);
            shine.lineTo(scr.left+u*0.80f,scr.top);shine.lineTo(scr.left+u*0.35f,scr.bottom);shine.close();
            cv.save();cv.clipRect(scr);cv.drawPath(shine,fill(0x40FFFFFF));cv.restore();
            Path base=new Path();
            base.moveTo(cx-w2,cy+h*0.58f);base.lineTo(cx+w2,cy+h*0.58f);
            base.lineTo(cx+w2+u*0.22f,cy+h*1.0f);base.lineTo(cx-w2-u*0.22f,cy+h*1.0f);base.close();
            cv.drawPath(base,grad(cx,cy,u,top,PT_MID));
            cv.drawPath(base,stroke(edge,Math.max(1.2f,u*0.04f)));
            cv.drawRoundRect(new RectF(cx-u*0.34f,cy+h*0.70f,cx+u*0.34f,cy+h*0.86f),
                u*0.04f,u*0.04f,fill(0x33000000));
            break; }
        case SERVER: {
            // PT Server-PT: tall blue tower, narrow, vents + LEDs.
            float w2=u*0.50f,h=u*0.98f;
            // right side face for 3D depth
            Path side=new Path();
            side.moveTo(cx+w2,cy-h+u*0.14f);side.lineTo(cx+w2+u*0.20f,cy-h);
            side.lineTo(cx+w2+u*0.20f,cy+h-u*0.14f);side.lineTo(cx+w2,cy+h);side.close();
            cv.drawPath(side,fill(PT_MID));
            cv.drawPath(side,stroke(edge,Math.max(1.2f,u*0.035f)));
            Path topFace=new Path();
            topFace.moveTo(cx-w2,cy-h+u*0.14f);topFace.lineTo(cx-w2+u*0.20f,cy-h);
            topFace.lineTo(cx+w2+u*0.20f,cy-h);topFace.lineTo(cx+w2,cy-h+u*0.14f);topFace.close();
            cv.drawPath(topFace,fill(0xFFC4DAEE));
            cv.drawPath(topFace,stroke(edge,Math.max(1.2f,u*0.035f)));
            RectF body=new RectF(cx-w2,cy-h+u*0.14f,cx+w2,cy+h);
            cv.drawRect(body,grad(cx,cy,u,PT_MID,bot));
            cv.drawRect(body,stroke(edge,Math.max(1.2f,u*0.04f)));
            gloss(cv,cx-w2*0.4f,cy-h*0.55f,w2*0.5f,h*0.35f);
            for(int i=0;i<3;i++){
                float y=cy-h+u*0.42f+i*u*0.58f;
                cv.drawRoundRect(new RectF(cx-w2+u*0.10f,y,cx+w2-u*0.10f,y+u*0.40f),
                    u*0.04f,u*0.04f,fill(0xFF24425E));
                cv.drawCircle(cx+w2-u*0.24f,y+u*0.20f,u*0.065f,fill(GREEN));
                Paint vent=stroke(0xFFB9D2E8,Math.max(1f,u*0.04f));
                for(int k=0;k<2;k++)cv.drawLine(cx-w2+u*0.20f,y+u*(0.14f+k*0.14f),
                    cx+w2-u*0.42f,y+u*(0.14f+k*0.14f),vent);
            }
            break; }
        case ASA: {
            // firewall: brick wall with shield
            float w2=u*0.95f,h=u*0.72f;
            RectF body=new RectF(cx-w2,cy-h,cx+w2,cy+h);
            cv.drawRoundRect(body,u*0.10f,u*0.10f,grad(cx,cy,u,PT_MID,bot));
            cv.drawRoundRect(body,u*0.10f,u*0.10f,stroke(edge,Math.max(1.2f,u*0.04f)));
            Paint brick=stroke(0x40FFFFFF,Math.max(1f,u*0.04f));
            for(int i=1;i<3;i++)cv.drawLine(cx-w2,cy-h+i*h*2/3,cx+w2,cy-h+i*h*2/3,brick);
            for(int r=0;r<3;r++)for(int i=0;i<2;i++){
                float x=cx-w2+(i+(r%2)*0.5f+0.75f)*(w2*2/3f);
                cv.drawLine(x,cy-h+r*h*2/3,x,cy-h+(r+1)*h*2/3,brick);}
            Path shield=new Path();
            shield.moveTo(cx,cy-h*0.55f);shield.lineTo(cx+u*0.34f,cy-h*0.34f);
            shield.lineTo(cx+u*0.34f,cy+u*0.10f);
            shield.quadTo(cx+u*0.34f,cy+h*0.45f,cx,cy+h*0.62f);
            shield.quadTo(cx-u*0.34f,cy+h*0.45f,cx-u*0.34f,cy+u*0.10f);
            shield.lineTo(cx-u*0.34f,cy-h*0.34f);shield.close();
            cv.drawPath(shield,fill(0xFFFFFFFF));
            cv.drawPath(shield,stroke(edge,Math.max(1.2f,u*0.04f)));
            arrow(cv,cx-u*0.18f,cy,cx+u*0.18f,cy,u*0.10f,0xFF1756C4);
            break; }
        case CLOUD: {
            Paint cp=fill(dark?0xFF5B7A99:0xFFDCE9F5);
            cv.drawCircle(cx-u*0.45f,cy+u*0.18f,u*0.42f,cp);
            cv.drawCircle(cx+u*0.05f,cy-u*0.22f,u*0.52f,cp);
            cv.drawCircle(cx+u*0.52f,cy+u*0.18f,u*0.40f,cp);
            cv.drawRect(new RectF(cx-u*0.85f,cy+u*0.10f,cx+u*0.90f,cy+u*0.52f),cp);
            Paint cs=stroke(dark?0xFFA8C6E0:0xFF54687C,Math.max(1.2f,u*0.045f));
            Path cloud=new Path();
            cloud.moveTo(cx-u*0.85f,cy+u*0.52f);
            cloud.arcTo(new RectF(cx-u*0.87f,cy-u*0.24f,cx-u*0.03f,cy+u*0.60f),90,150,false);
            cloud.arcTo(new RectF(cx-u*0.47f,cy-u*0.74f,cx+u*0.57f,cy+u*0.30f),180,165,false);
            cloud.arcTo(new RectF(cx+u*0.12f,cy-u*0.22f,cx+u*0.92f,cy+u*0.58f),225,135,false);
            cloud.lineTo(cx-u*0.85f,cy+u*0.52f);cloud.close();
            cv.drawPath(cloud,cs);
            arrow(cv,cx-u*0.42f,cy+u*0.16f,cx+u*0.42f,cy+u*0.16f,u*0.10f,dark?0xFFA8CCFF:0xFF1756C4);
            arrow(cv,cx+u*0.42f,cy+u*0.38f,cx-u*0.42f,cy+u*0.38f,u*0.10f,dark?0xFFA8CCFF:0xFF1756C4);
            break; }
        case AP: {
            // ceiling AP: dome with signal arcs above, no antennas
            Paint arc=stroke(ORANGE,Math.max(2f,u*0.10f));
            for(int i=1;i<=3;i++){float r=u*0.24f*i;
                cv.drawArc(new RectF(cx-r,cy-u*0.30f-r,cx+r,cy-u*0.30f+r),-140,100,false,arc);}
            cv.drawCircle(cx,cy-u*0.30f,u*0.09f,fill(ORANGE));
            Path dome=new Path();
            dome.moveTo(cx-u*0.78f,cy+u*0.62f);
            dome.arcTo(new RectF(cx-u*0.78f,cy-u*0.16f,cx+u*0.78f,cy+u*0.62f),180,180,false);
            dome.close();
            cv.drawPath(dome,grad(cx,cy,u,0xFFC4DAEE,PT_MID));
            cv.drawPath(dome,stroke(edge,Math.max(1.2f,u*0.04f)));
            cv.drawRoundRect(new RectF(cx-u*0.78f,cy+u*0.56f,cx+u*0.78f,cy+u*0.72f),
                u*0.06f,u*0.06f,grad(cx,cy,u,PT_MID,bot));
            cv.drawRoundRect(new RectF(cx-u*0.78f,cy+u*0.56f,cx+u*0.78f,cy+u*0.72f),
                u*0.06f,u*0.06f,stroke(edge,Math.max(1.2f,u*0.035f)));
            cv.drawCircle(cx,cy+u*0.64f,Math.max(1.6f,u*0.06f),fill(GREEN));
            break; }
        case WIRELESS: {
            // PT WRT300N-style: blue box, two antennas, signal arcs.
            Paint ant=stroke(edge,Math.max(2f,u*0.09f));
            cv.drawLine(cx-u*0.60f,cy+u*0.30f,cx-u*0.94f,cy-u*0.78f,ant);
            cv.drawLine(cx+u*0.60f,cy+u*0.30f,cx+u*0.94f,cy-u*0.78f,ant);
            cv.drawCircle(cx-u*0.94f,cy-u*0.78f,u*0.09f,fill(edge));
            cv.drawCircle(cx+u*0.94f,cy-u*0.78f,u*0.09f,fill(edge));
            Paint arc=stroke(ORANGE,Math.max(2f,u*0.10f));
            for(int i=1;i<=2;i++){float r=u*0.30f*i;
                cv.drawArc(new RectF(cx-r,cy-u*0.08f-r,cx+r,cy-u*0.08f+r),-135,90,false,arc);}
            cv.drawCircle(cx,cy-u*0.08f,u*0.09f,fill(ORANGE));
            float w2=u*0.98f,topY=cy+u*0.18f,hh=u*0.52f,topOff=u*0.16f;
            Path topFace=new Path();
            topFace.moveTo(cx-w2,topY+topOff);topFace.lineTo(cx-w2+u*0.24f,topY);
            topFace.lineTo(cx+w2,topY);topFace.lineTo(cx+w2-u*0.24f,topY+topOff);topFace.close();
            cv.drawPath(topFace,grad(cx,topY,u,0xFFC4DAEE,top));
            cv.drawPath(topFace,stroke(edge,Math.max(1.2f,u*0.035f)));
            Path side=new Path();
            side.moveTo(cx+w2-u*0.24f,topY+topOff);side.lineTo(cx+w2,topY);
            side.lineTo(cx+w2,topY+hh);side.lineTo(cx+w2-u*0.24f,topY+topOff+hh);side.close();
            cv.drawPath(side,fill(PT_MID));
            cv.drawPath(side,stroke(edge,Math.max(1.2f,u*0.035f)));
            RectF body=new RectF(cx-w2,topY+topOff,cx+w2-u*0.24f,topY+topOff+hh);
            cv.drawRect(body,grad(cx,cy,u,PT_MID,bot));
            cv.drawRect(body,stroke(edge,Math.max(1.2f,u*0.035f)));
            for(int i=0;i<4;i++)
                cv.drawCircle(cx-u*0.68f+i*u*0.30f,topY+topOff+hh/2,u*0.06f,fill(GREEN));
            break; }
        }
    }

    // cable glyphs for the 连接 tray, like PT connection icons
    static void drawCable(Canvas cv,String kind,float cx,float cy,float size,boolean dark){
        float u=size/2f;
        int line=dark?0xFFD7DEE6:0xFF222222;
        if("auto".equals(kind)){
            // lightning bolt (PT automatically-choose-connection icon)
            Path bolt=new Path();
            bolt.moveTo(cx+u*0.24f,cy-u*0.80f);bolt.lineTo(cx-u*0.42f,cy+u*0.18f);
            bolt.lineTo(cx-u*0.02f,cy+u*0.18f);bolt.lineTo(cx-u*0.24f,cy+u*0.80f);
            bolt.lineTo(cx+u*0.46f,cy-u*0.20f);bolt.lineTo(cx+u*0.04f,cy-u*0.20f);bolt.close();
            cv.drawPath(bolt,fill(0xFFE8821E));
            cv.drawPath(bolt,stroke(0xFFB96F00,Math.max(1.2f,u*0.05f)));
            return;
        }
        if("console".equals(kind)){
            Paint cp=stroke(dark?0xFF7FB3D5:0xFF35719F,Math.max(2.5f,u*0.13f));
            Path path=new Path();
            path.moveTo(cx-u*0.9f,cy+u*0.7f);
            path.cubicTo(cx-u*0.9f,cy-u*0.8f,cx+u*0.9f,cy-u*0.8f,cx+u*0.9f,cy+u*0.7f);
            cv.drawPath(path,cp);
            plug(cv,cx-u*0.9f,cy+u*0.7f,u,dark);
            plug(cv,cx+u*0.9f,cy+u*0.7f,u,dark);
            return;
        }
        if("serial".equals(kind)){
            Paint sp=stroke(0xFFD32F2F,Math.max(2.5f,u*0.13f));
            Path path=new Path();
            path.moveTo(cx-u*0.92f,cy);
            path.lineTo(cx-u*0.45f,cy-u*0.55f);path.lineTo(cx-u*0.1f,cy+u*0.55f);
            path.lineTo(cx+u*0.3f,cy-u*0.55f);path.lineTo(cx+u*0.92f,cy);
            cv.drawPath(path,sp);
            plug(cv,cx-u*0.92f,cy,u,dark);
            plug(cv,cx+u*0.92f,cy,u,dark);
            return;
        }
        Paint p=stroke("fiber".equals(kind)?(dark?ORANGE:0xFFC25E00):line,Math.max(2.5f,u*0.13f));
        if("cross".equals(kind))p.setPathEffect(new DashPathEffect(new float[]{u*0.34f,u*0.22f},0));
        Path path=new Path();
        path.moveTo(cx-u*0.92f,cy+u*0.55f);
        path.cubicTo(cx-u*0.35f,cy-u*0.75f,cx+u*0.35f,cy+u*0.75f,cx+u*0.92f,cy-u*0.55f);
        cv.drawPath(path,p);
        // RJ45 plugs at both ends
        plug(cv,cx-u*0.92f,cy+u*0.55f,u,dark);
        plug(cv,cx+u*0.92f,cy-u*0.55f,u,dark);
    }
    static void plug(Canvas cv,float x,float y,float u,boolean dark){
        RectF r=new RectF(x-u*0.17f,y-u*0.17f,x+u*0.17f,y+u*0.17f);
        cv.drawRoundRect(r,u*0.05f,u*0.05f,fill(dark?0xFF3A4654:0xFFE8EDF2));
        cv.drawRoundRect(r,u*0.05f,u*0.05f,stroke(dark?0xFF8A99AB:0xFF54687C,Math.max(1f,u*0.04f)));
        Paint gold=stroke(0xFFD9A62E,Math.max(1f,u*0.05f));
        for(int i=-1;i<=1;i++)cv.drawLine(x+i*u*0.09f,y-u*0.10f,x+i*u*0.09f,y+u*0.02f,gold);
    }
}

class IconView extends View {
    static final float DEF_DP=36f;
    DevType type; String cable; boolean dark;
    // v1.9.1 hotfix: a plain View with WRAP_CONTENT measures to the full
    // AT_MOST spec (getDefaultSize), so an icon without explicit params
    // stretched to fill its parent and crushed the canvas. Default to a
    // sane glyph box; EXACTLY still honoured, AT_MOST capped.
    protected void onMeasure(int wSpec,int hSpec){
        int def=(int)(DEF_DP*Icons.density+0.5f);
        setMeasuredDimension(resolveSize(def,wSpec),resolveSize(def,hSpec));
    }

    IconView(Context c,DevType t,boolean dark){super(c);type=t;this.dark=dark;}
    IconView(Context c,String cable,boolean dark){super(c);this.cable=cable;this.dark=dark;}
    protected void onDraw(Canvas cv){
        super.onDraw(cv);
        float size=Math.min(getWidth(),getHeight())*0.94f;
        if(cable!=null)Icons.drawCable(cv,cable,getWidth()/2f,getHeight()/2f,size,dark);
        else if(type!=null)Icons.draw(cv,type,getWidth()/2f,getHeight()/2f,size,dark);
    }
}

// Small drawn glyphs for the PT-style menu toolbar + common-tools rail.
class ToolIconView extends View {
    static final float DEF_DP=24f;
    String kind; boolean dark; int tint;
    // v1.9.1 hotfix: a plain View with WRAP_CONTENT measures to the full
    // AT_MOST spec (getDefaultSize), so an icon without explicit params
    // stretched to fill its parent and crushed the canvas. Default to a
    // sane glyph box; EXACTLY still honoured, AT_MOST capped.
    protected void onMeasure(int wSpec,int hSpec){
        int def=(int)(DEF_DP*Icons.density+0.5f);
        setMeasuredDimension(resolveSize(def,wSpec),resolveSize(def,hSpec));
    }

    ToolIconView(Context c,String kind,boolean dark,int tint){
        super(c);this.kind=kind;this.dark=dark;this.tint=tint;}
    protected void onDraw(Canvas cv){
        super.onDraw(cv);
        float cx=getWidth()/2f,cy=getHeight()/2f;
        // v1.9 icon system: glyph capped at ~19dp however big the touch
        // target is, one stroke weight, optical sizes normalized.
        float box=Math.min(getWidth(),getHeight());
        // v3.0.0 one icon geometry: glyph box ICON_GLYPH_DP,
        // stroke ICON_STROKE_DP, however big the touch target is.
        float u=Math.min(box*0.46f,
            UiTokens.ICON_GLYPH_DP/2f*Icons.density);
        // desktop/small-set glyphs were drawn at ~0.52 scale: normalize
        if(kind.equals("back")||kind.equals("mail")||kind.equals("ftp")
            ||kind.equals("folder")||kind.equals("web")||kind.equals("globe")
            ||kind.equals("term")||kind.equals("console")||kind.equals("wifi")
            ||kind.equals("traffic")||kind.equals("edit")||kind.equals("text")
            ||kind.equals("ipcfg")||kind.equals("server")||kind.equals("service")
            ||kind.equals("settings")||kind.equals("key"))u*=1.58f;
        boolean chevKind=kind.equals("chevron")||kind.equals("down");
        if(chevKind)u*=0.78f; // small thin chevron, matched to row text
        int ink=tint;
        float sw=Math.min((chevKind?UiTokens.CHEVRON_STROKE_DP
            :UiTokens.ICON_STROKE_DP)*Icons.density,u*0.22f);
        Paint st=Icons.stroke(ink,sw);
        Paint fl=Icons.fill(ink);
        if(kind.equals("new")){ // blank page with folded corner
            Path p=new Path();p.moveTo(cx-u*0.55f,cy-u*0.85f);p.lineTo(cx+u*0.25f,cy-u*0.85f);
            p.lineTo(cx+u*0.55f,cy-u*0.55f);p.lineTo(cx+u*0.55f,cy+u*0.85f);p.lineTo(cx-u*0.55f,cy+u*0.85f);p.close();
            cv.drawPath(p,st);
            cv.drawLine(cx+u*0.25f,cy-u*0.85f,cx+u*0.25f,cy-u*0.55f,st);
            cv.drawLine(cx+u*0.25f,cy-u*0.55f,cx+u*0.55f,cy-u*0.55f,st);
        }else if(kind.equals("open")){ // folder
            Path p=new Path();p.moveTo(cx-u*0.85f,cy-u*0.45f);p.lineTo(cx-u*0.25f,cy-u*0.45f);
            p.lineTo(cx-u*0.05f,cy-u*0.20f);p.lineTo(cx+u*0.85f,cy-u*0.20f);
            p.lineTo(cx+u*0.70f,cy+u*0.65f);p.lineTo(cx-u*0.85f,cy+u*0.65f);p.close();
            cv.drawPath(p,st);
        }else if(kind.equals("save")){ // floppy: rounded body, shutter, label
            Path p=new Path();
            p.moveTo(cx-u*0.58f,cy-u*0.66f);p.lineTo(cx+u*0.34f,cy-u*0.66f);
            p.lineTo(cx+u*0.58f,cy-u*0.42f);p.lineTo(cx+u*0.58f,cy+u*0.62f);
            p.quadTo(cx+u*0.58f,cy+u*0.66f,cx+u*0.54f,cy+u*0.66f);
            p.lineTo(cx-u*0.54f,cy+u*0.66f);
            p.quadTo(cx-u*0.58f,cy+u*0.66f,cx-u*0.58f,cy+u*0.62f);
            p.lineTo(cx-u*0.58f,cy-u*0.62f);
            p.quadTo(cx-u*0.58f,cy-u*0.66f,cx-u*0.58f,cy-u*0.66f);p.close();
            cv.drawPath(p,st);
            cv.drawRect(new RectF(cx-u*0.30f,cy-u*0.66f,cx+u*0.26f,cy-u*0.16f),st);
            cv.drawRect(new RectF(cx+u*0.06f,cy-u*0.54f,cx+u*0.18f,cy-u*0.28f),fl);
            cv.drawRect(new RectF(cx-u*0.36f,cy+u*0.06f,cx+u*0.36f,cy+u*0.66f),st);
            cv.drawLine(cx-u*0.22f,cy+u*0.30f,cx+u*0.22f,cy+u*0.30f,st);
            cv.drawLine(cx-u*0.22f,cy+u*0.48f,cx+u*0.08f,cy+u*0.48f,st);
        }else if(kind.equals("zoomin")||kind.equals("zoomout")||kind.equals("inspect")){
            cv.drawCircle(cx-u*0.18f,cy-u*0.18f,u*0.55f,st);
            cv.drawLine(cx+u*0.22f,cy+u*0.22f,cx+u*0.8f,cy+u*0.8f,st);
            cv.drawLine(cx-u*0.45f,cy-u*0.18f,cx+u*0.09f,cy-u*0.18f,st);
            if(!kind.equals("zoomout"))cv.drawLine(cx-u*0.18f,cy-u*0.45f,cx-u*0.18f,cy+u*0.09f,st);
        }else if(kind.equals("fit")){ // frame corners
            float a=u*0.8f,b=u*0.35f;
            cv.drawLine(cx-a,cy-b,cx-a,cy-a,st);cv.drawLine(cx-a,cy-a,cx-b,cy-a,st);
            cv.drawLine(cx+b,cy-a,cx+a,cy-a,st);cv.drawLine(cx+a,cy-a,cx+a,cy-b,st);
            cv.drawLine(cx+a,cy+b,cx+a,cy+a,st);cv.drawLine(cx+a,cy+a,cx+b,cy+a,st);
            cv.drawLine(cx-b,cy+a,cx-a,cy+a,st);cv.drawLine(cx-a,cy+a,cx-a,cy+b,st);
        }else if(kind.equals("select")){ // cursor arrow
            Path p=new Path();p.moveTo(cx-u*0.45f,cy-u*0.85f);p.lineTo(cx+u*0.55f,cy+u*0.25f);
            p.lineTo(cx+u*0.05f,cy+u*0.30f);p.lineTo(cx+u*0.35f,cy+u*0.85f);
            p.lineTo(cx+u*0.05f,cy+u*0.95f);p.lineTo(cx-u*0.25f,cy+u*0.42f);
            p.lineTo(cx-u*0.45f,cy+u*0.75f);p.close();
            cv.drawPath(p,fl);
        }else if(kind.equals("delete")){ // X in circle
            cv.drawCircle(cx,cy,u*0.78f,st);
            cv.drawLine(cx-u*0.32f,cy-u*0.32f,cx+u*0.32f,cy+u*0.32f,st);
            cv.drawLine(cx+u*0.32f,cy-u*0.32f,cx-u*0.32f,cy+u*0.32f,st);
        }else if(kind.equals("note")){ // sticky note
            RectF r=new RectF(cx-u*0.65f,cy-u*0.75f,cx+u*0.65f,cy+u*0.75f);
            cv.drawRoundRect(r,u*0.1f,u*0.1f,Icons.fill(dark?0xFF3A3520:0xFFFFE9A8));
            cv.drawRoundRect(r,u*0.1f,u*0.1f,st);
            Paint ln=st;
            cv.drawLine(cx-u*0.4f,cy-u*0.35f,cx+u*0.4f,cy-u*0.35f,ln);
            cv.drawLine(cx-u*0.4f,cy,cx+u*0.4f,cy,ln);
            cv.drawLine(cx-u*0.4f,cy+u*0.35f,cx+u*0.1f,cy+u*0.35f,ln);
        }else if(kind.equals("pdu")){ // envelope
            RectF r=new RectF(cx-u*0.85f,cy-u*0.55f,cx+u*0.85f,cy+u*0.55f);
            cv.drawRoundRect(r,u*0.08f,u*0.08f,st);
            Paint ln=st;
            cv.drawLine(cx-u*0.85f,cy-u*0.55f,cx,cy+u*0.15f,ln);
            cv.drawLine(cx+u*0.85f,cy-u*0.55f,cx,cy+u*0.15f,ln);
        }else if(kind.equals("cpdu")){ // open envelope (complex PDU)
            RectF r=new RectF(cx-u*0.85f,cy-u*0.35f,cx+u*0.85f,cy+u*0.75f);
            cv.drawRoundRect(r,u*0.08f,u*0.08f,st);
            Path flap=new Path();flap.moveTo(cx-u*0.85f,cy-u*0.35f);
            flap.lineTo(cx,cy-u*0.95f);flap.lineTo(cx+u*0.85f,cy-u*0.35f);flap.close();
            cv.drawPath(flap,st);
            cv.drawCircle(cx,cy+u*0.2f,u*0.16f,fl);
        }else if(kind.equals("move")){ // four-way move arrows
            cv.drawLine(cx-u*0.8f,cy,cx+u*0.8f,cy,st);
            cv.drawLine(cx,cy-u*0.8f,cx,cy+u*0.8f,st);
            Path p=new Path();
            p.moveTo(cx,cy-u*0.95f);p.lineTo(cx-u*0.22f,cy-u*0.55f);p.lineTo(cx+u*0.22f,cy-u*0.55f);p.close();
            p.moveTo(cx,cy+u*0.95f);p.lineTo(cx-u*0.22f,cy+u*0.55f);p.lineTo(cx+u*0.22f,cy+u*0.55f);p.close();
            p.moveTo(cx-u*0.95f,cy);p.lineTo(cx-u*0.55f,cy-u*0.22f);p.lineTo(cx-u*0.55f,cy+u*0.22f);p.close();
            p.moveTo(cx+u*0.95f,cy);p.lineTo(cx+u*0.55f,cy-u*0.22f);p.lineTo(cx+u*0.55f,cy+u*0.22f);p.close();
            cv.drawPath(p,fl);
        }else if(kind.equals("line")){
            cv.drawLine(cx-u*0.8f,cy+u*0.6f,cx+u*0.8f,cy-u*0.6f,st);
        }else if(kind.equals("rect")){
            cv.drawRect(new RectF(cx-u*0.8f,cy-u*0.55f,cx+u*0.8f,cy+u*0.55f),st);
        }else if(kind.equals("ellipse")){
            cv.drawOval(new RectF(cx-u*0.85f,cy-u*0.55f,cx+u*0.85f,cy+u*0.55f),st);
        }else if(kind.equals("menu")){ // hamburger
            for(int i=-1;i<=1;i++)cv.drawLine(cx-u*0.58f,cy+i*u*0.38f,cx+u*0.58f,cy+i*u*0.38f,st);
        }else if(kind.equals("file")){ // .pkt-style project file
            Path p=new Path();p.moveTo(cx-u*0.55f,cy-u*0.9f);p.lineTo(cx+u*0.25f,cy-u*0.9f);
            p.lineTo(cx+u*0.6f,cy-u*0.55f);p.lineTo(cx+u*0.6f,cy+u*0.9f);p.lineTo(cx-u*0.55f,cy+u*0.9f);p.close();
            cv.drawPath(p,st);
            Paint ln=st;
            cv.drawLine(cx-u*0.35f,cy-u*0.1f,cx+u*0.4f,cy-u*0.1f,ln);
            cv.drawLine(cx-u*0.35f,cy+u*0.25f,cx+u*0.4f,cy+u*0.25f,ln);
            cv.drawLine(cx-u*0.35f,cy+u*0.6f,cx+u*0.15f,cy+u*0.6f,ln);
        }else if(kind.equals("play")){
            Path p=new Path();p.moveTo(cx-u*0.5f,cy-u*0.8f);p.lineTo(cx+u*0.75f,cy);
            p.lineTo(cx-u*0.5f,cy+u*0.8f);p.close();cv.drawPath(p,fl);
        }else if(kind.equals("pause")){
            cv.drawRect(new RectF(cx-u*0.6f,cy-u*0.8f,cx-u*0.15f,cy+u*0.8f),fl);
            cv.drawRect(new RectF(cx+u*0.15f,cy-u*0.8f,cx+u*0.6f,cy+u*0.8f),fl);
        }else if(kind.equals("back")){ // clean single chevron-left
            Path pth=new Path();pth.moveTo(cx+u*0.22f,cy-u*0.42f);
            pth.lineTo(cx-u*0.24f,cy);pth.lineTo(cx+u*0.22f,cy+u*0.42f);
            cv.drawPath(pth,st);
        }else if(kind.equals("mail")){ // envelope + flap
            cv.drawRoundRect(new RectF(cx-u*0.52f,cy-u*0.34f,cx+u*0.52f,cy+u*0.36f),u*0.08f,u*0.08f,st);
            Path pth=new Path();pth.moveTo(cx-u*0.52f,cy-u*0.3f);pth.lineTo(cx,cy+u*0.08f);
            pth.lineTo(cx+u*0.52f,cy-u*0.3f);cv.drawPath(pth,st);
        }else if(kind.equals("ftp")||kind.equals("folder")){ // folder + arrow
            Path pth=new Path();pth.moveTo(cx-u*0.52f,cy+u*0.36f);pth.lineTo(cx-u*0.52f,cy-u*0.3f);
            pth.lineTo(cx-u*0.14f,cy-u*0.3f);pth.lineTo(cx+u*0.02f,cy-u*0.12f);
            pth.lineTo(cx+u*0.52f,cy-u*0.12f);pth.lineTo(cx+u*0.52f,cy+u*0.36f);pth.close();
            cv.drawPath(pth,st);
            cv.drawLine(cx,cy-u*0.02f,cx,cy+u*0.24f,st);
            cv.drawLine(cx-u*0.12f,cy+u*0.12f,cx,cy+u*0.26f,st);
            cv.drawLine(cx+u*0.12f,cy+u*0.12f,cx,cy+u*0.26f,st);
        }else if(kind.equals("web")||kind.equals("globe")){ // globe
            cv.drawCircle(cx,cy,u*0.46f,st);
            cv.drawOval(new RectF(cx-u*0.2f,cy-u*0.46f,cx+u*0.2f,cy+u*0.46f),st);
            cv.drawLine(cx-u*0.46f,cy,cx+u*0.46f,cy,st);
        }else if(kind.equals("term")||kind.equals("console")){ // terminal >_
            cv.drawRoundRect(new RectF(cx-u*0.52f,cy-u*0.4f,cx+u*0.52f,cy+u*0.4f),u*0.1f,u*0.1f,st);
            Path pth=new Path();pth.moveTo(cx-u*0.3f,cy-u*0.18f);pth.lineTo(cx-u*0.08f,cy);
            pth.lineTo(cx-u*0.3f,cy+u*0.18f);cv.drawPath(pth,st);
            cv.drawLine(cx+u*0.02f,cy+u*0.2f,cx+u*0.3f,cy+u*0.2f,st);
        }else if(kind.equals("wifi")){ // wifi arcs + dot
            for(int i=1;i<=3;i++){float r=u*0.17f*i;
                cv.drawArc(new RectF(cx-r,cy+u*0.28f-r,cx+r,cy+u*0.28f+r),-140,100,false,st);}
            Paint dp2=new Paint(Paint.ANTI_ALIAS_FLAG);dp2.setColor(st.getColor());
            cv.drawCircle(cx,cy+u*0.3f,u*0.07f,dp2);
        }else if(kind.equals("traffic")){ // pulse / packets
            Path pth=new Path();pth.moveTo(cx-u*0.54f,cy);pth.lineTo(cx-u*0.2f,cy);
            pth.lineTo(cx-u*0.06f,cy-u*0.34f);pth.lineTo(cx+u*0.12f,cy+u*0.3f);
            pth.lineTo(cx+u*0.24f,cy);pth.lineTo(cx+u*0.54f,cy);cv.drawPath(pth,st);
        }else if(kind.equals("edit")||kind.equals("text")){ // document + lines
            Path pth=new Path();pth.moveTo(cx-u*0.34f,cy-u*0.52f);pth.lineTo(cx+u*0.14f,cy-u*0.52f);
            pth.lineTo(cx+u*0.38f,cy-u*0.28f);pth.lineTo(cx+u*0.38f,cy+u*0.52f);
            pth.lineTo(cx-u*0.34f,cy+u*0.52f);pth.close();cv.drawPath(pth,st);
            cv.drawLine(cx-u*0.18f,cy-u*0.08f,cx+u*0.2f,cy-u*0.08f,st);
            cv.drawLine(cx-u*0.18f,cy+u*0.14f,cx+u*0.2f,cy+u*0.14f,st);
            cv.drawLine(cx-u*0.18f,cy+u*0.36f,cx+u*0.06f,cy+u*0.36f,st);
        }else if(kind.equals("ipcfg")){ // sliders
            for(int i=-1;i<=1;i++){float yy=cy+i*u*0.3f;
                cv.drawLine(cx-u*0.5f,yy,cx+u*0.5f,yy,st);
                cv.drawCircle(cx+(i==0?u*0.18f:-u*0.16f),yy,u*0.1f,st);}
        }else if(kind.equals("server")||kind.equals("service")){ // stacked units
            cv.drawRoundRect(new RectF(cx-u*0.5f,cy-u*0.44f,cx+u*0.5f,cy-u*0.04f),u*0.08f,u*0.08f,st);
            cv.drawRoundRect(new RectF(cx-u*0.5f,cy+u*0.08f,cx+u*0.5f,cy+u*0.48f),u*0.08f,u*0.08f,st);
            Paint dp3=new Paint(Paint.ANTI_ALIAS_FLAG);dp3.setColor(st.getColor());
            cv.drawCircle(cx-u*0.32f,cy-u*0.24f,u*0.06f,dp3);
            cv.drawCircle(cx-u*0.32f,cy+u*0.28f,u*0.06f,dp3);
        }else if(kind.equals("settings")){ // gear: 8 teeth + hub
            Path gp=new Path();
            for(int i=0;i<8;i++){
                double a=i*Math.PI/4;
                double[] angs={a-0.30,a-0.16,a+0.16,a+0.30};
                float[] rads={u*0.40f,u*0.56f,u*0.56f,u*0.40f};
                for(int k=0;k<4;k++){
                    float px=cx+(float)Math.cos(angs[k])*rads[k];
                    float py=cy+(float)Math.sin(angs[k])*rads[k];
                    if(i==0&&k==0)gp.moveTo(px,py);else gp.lineTo(px,py);}
            }
            gp.close();cv.drawPath(gp,st);
            cv.drawCircle(cx,cy,u*0.17f,st);
        }else if(kind.equals("key")){ // AAA key
            cv.drawCircle(cx-u*0.24f,cy-u*0.24f,u*0.26f,st);
            cv.drawLine(cx-u*0.06f,cy-u*0.06f,cx+u*0.48f,cy+u*0.48f,st);
            cv.drawLine(cx+u*0.28f,cy+u*0.28f,cx+u*0.48f,cy+u*0.14f,st);
            cv.drawLine(cx+u*0.42f,cy+u*0.42f,cx+u*0.56f,cy+u*0.28f,st);
        }else if(kind.equals("check")){ // shield + tick (self-check)
            Path p=new Path();p.moveTo(cx,cy-u*0.85f);
            p.lineTo(cx+u*0.65f,cy-u*0.55f);p.lineTo(cx+u*0.65f,cy+u*0.1f);
            p.quadTo(cx+u*0.65f,cy+u*0.65f,cx,cy+u*0.9f);
            p.quadTo(cx-u*0.65f,cy+u*0.65f,cx-u*0.65f,cy+u*0.1f);
            p.lineTo(cx-u*0.65f,cy-u*0.55f);p.close();cv.drawPath(p,st);
            Path t=new Path();t.moveTo(cx-u*0.32f,cy);
            t.lineTo(cx-u*0.08f,cy+u*0.28f);t.lineTo(cx+u*0.36f,cy-u*0.3f);
            cv.drawPath(t,st);
        }else if(kind.equals("overflow")){ // three vertical dots
            for(int i=-1;i<=1;i++)cv.drawCircle(cx,cy+i*u*0.46f,u*0.11f,fl);
        }else if(kind.equals("close")){ // X
            cv.drawLine(cx-u*0.42f,cy-u*0.42f,cx+u*0.42f,cy+u*0.42f,st);
            cv.drawLine(cx+u*0.42f,cy-u*0.42f,cx-u*0.42f,cy+u*0.42f,st);
        }else if(kind.equals("plus")){
            cv.drawLine(cx-u*0.5f,cy,cx+u*0.5f,cy,st);
            cv.drawLine(cx,cy-u*0.5f,cx,cy+u*0.5f,st);
        }else if(kind.equals("minus")){
            cv.drawLine(cx-u*0.5f,cy,cx+u*0.5f,cy,st);
        }else if(kind.equals("reset")){ // circular arrow
            cv.drawArc(new RectF(cx-u*0.58f,cy-u*0.58f,cx+u*0.58f,cy+u*0.58f),
                -50,290,false,st);
            Path ah=new Path();
            ah.moveTo(cx+u*0.62f,cy-u*0.72f);ah.lineTo(cx+u*0.30f,cy-u*0.38f);
            ah.lineTo(cx+u*0.72f,cy-u*0.30f);ah.close();cv.drawPath(ah,fl);
        }else if(kind.equals("prev")||kind.equals("next")){
            float dir=kind.equals("next")?1:-1;
            Path p=new Path();p.moveTo(cx-dir*u*0.55f,cy-u*0.8f);
            p.lineTo(cx+dir*u*0.45f,cy);p.lineTo(cx-dir*u*0.55f,cy+u*0.8f);p.close();
            cv.drawPath(p,fl);
            cv.drawRect(new RectF(cx+dir*u*0.55f-u*0.12f,cy-u*0.8f,
                cx+dir*u*0.55f+u*0.12f,cy+u*0.8f),fl);
        }else if(kind.equals("undo")){
            Path p=new Path();p.moveTo(cx+u*0.75f,cy+u*0.55f);
            p.quadTo(cx+u*0.75f,cy-u*0.55f,cx-u*0.1f,cy-u*0.55f);
            p.lineTo(cx-u*0.75f,cy-u*0.55f);
            cv.drawPath(p,st);
            Path ah=new Path();ah.moveTo(cx-u*0.85f,cy-u*0.55f);
            ah.lineTo(cx-u*0.4f,cy-u*0.9f);ah.lineTo(cx-u*0.4f,cy-u*0.2f);ah.close();
            cv.drawPath(ah,fl);
        }else if(kind.equals("clock")){
            cv.drawCircle(cx,cy,u*0.8f,st);
            cv.drawLine(cx,cy,cx,cy-u*0.5f,st);
            cv.drawLine(cx,cy,cx+u*0.4f,cy+u*0.15f,st);
        }else if(kind.equals("book")){
            Path p=new Path();p.moveTo(cx,cy-u*0.7f);
            p.quadTo(cx-u*0.5f,cy-u*0.95f,cx-u*0.85f,cy-u*0.8f);
            p.lineTo(cx-u*0.85f,cy+u*0.8f);
            p.quadTo(cx-u*0.5f,cy+u*0.6f,cx,cy+u*0.8f);
            p.quadTo(cx+u*0.5f,cy+u*0.6f,cx+u*0.85f,cy+u*0.8f);
            p.lineTo(cx+u*0.85f,cy-u*0.8f);
            p.quadTo(cx+u*0.5f,cy-u*0.95f,cx,cy-u*0.7f);p.close();
            cv.drawPath(p,st);cv.drawLine(cx,cy-u*0.7f,cx,cy+u*0.8f,st);
        }else if(kind.equals("export")||kind.equals("import")){ // tray + arrow
            float dir=kind.equals("export")?-1:1;
            cv.drawLine(cx,cy-dir*u*0.8f,cx,cy+dir*u*0.25f,st);
            Path ah=new Path();ah.moveTo(cx-u*0.35f,cy+dir*u*0.05f);
            ah.lineTo(cx,cy+dir*u*0.45f);ah.lineTo(cx+u*0.35f,cy+dir*u*0.05f);
            cv.drawPath(ah,st);
            Path tray=new Path();tray.moveTo(cx-u*0.8f,cy+u*0.35f);
            tray.lineTo(cx-u*0.8f,cy+u*0.8f);tray.lineTo(cx+u*0.8f,cy+u*0.8f);
            tray.lineTo(cx+u*0.8f,cy+u*0.35f);cv.drawPath(tray,st);
        }else if(kind.equals("share")){ // nodes
            cv.drawLine(cx-u*0.45f,cy,cx+u*0.5f,cy-u*0.55f,st);
            cv.drawLine(cx-u*0.45f,cy,cx+u*0.5f,cy+u*0.55f,st);
            cv.drawCircle(cx-u*0.55f,cy,u*0.22f,fl);
            cv.drawCircle(cx+u*0.6f,cy-u*0.62f,u*0.22f,fl);
            cv.drawCircle(cx+u*0.6f,cy+u*0.62f,u*0.22f,fl);
        }else if(kind.equals("copy")){ // two sheets
            cv.drawRoundRect(new RectF(cx-u*0.25f,cy-u*0.8f,cx+u*0.7f,cy+u*0.45f),u*0.1f,u*0.1f,st);
            cv.drawRoundRect(new RectF(cx-u*0.7f,cy-u*0.4f,cx+u*0.25f,cy+u*0.8f),u*0.1f,u*0.1f,st);
        }else if(kind.equals("grid")){ // dots grid
            for(int i=-1;i<=1;i++)for(int j=-1;j<=1;j++)
                cv.drawCircle(cx+i*u*0.5f,cy+j*u*0.5f,u*0.09f,fl);
        }else if(kind.equals("eye")){ // eye
            Path p=new Path();p.moveTo(cx-u*0.85f,cy);
            p.quadTo(cx,cy-u*0.85f,cx+u*0.85f,cy);
            p.quadTo(cx,cy+u*0.85f,cx-u*0.85f,cy);p.close();
            cv.drawPath(p,st);cv.drawCircle(cx,cy,u*0.26f,fl);
        }else if(kind.equals("calc")){ // calculator
            cv.drawRoundRect(new RectF(cx-u*0.5f,cy-u*0.8f,cx+u*0.5f,cy+u*0.8f),u*0.12f,u*0.12f,st);
            cv.drawLine(cx-u*0.3f,cy-u*0.45f,cx+u*0.3f,cy-u*0.45f,st);
            for(int i=0;i<3;i++)for(int j=0;j<2;j++)
                cv.drawCircle(cx-u*0.25f+i*u*0.25f,cy-u*0.05f+j*u*0.35f,u*0.06f,fl);
        }else if(kind.equals("list")){ // list rows
            for(int i=-1;i<=1;i++){float yy=cy+i*u*0.45f;
                cv.drawCircle(cx-u*0.65f,yy,u*0.08f,fl);
                cv.drawLine(cx-u*0.35f,yy,cx+u*0.75f,yy,st);}
        }else if(kind.equals("theme")){ // half-filled circle
            cv.drawCircle(cx,cy,u*0.7f,st);
            Path p=new Path();p.moveTo(cx,cy-u*0.7f);
            p.arcTo(new RectF(cx-u*0.7f,cy-u*0.7f,cx+u*0.7f,cy+u*0.7f),-90,180,false);
            p.close();cv.drawPath(p,fl);
        }else if(kind.equals("spark")){ // AI sparkle: 4-point star + dot
            Path p=new Path();
            p.moveTo(cx,cy-u*0.85f);
            p.quadTo(cx+u*0.16f,cy-u*0.16f,cx+u*0.85f,cy);
            p.quadTo(cx+u*0.16f,cy+u*0.16f,cx,cy+u*0.85f);
            p.quadTo(cx-u*0.16f,cy+u*0.16f,cx-u*0.85f,cy);
            p.quadTo(cx-u*0.16f,cy-u*0.16f,cx,cy-u*0.85f);
            p.close();cv.drawPath(p,fl);
            cv.drawCircle(cx+u*0.62f,cy-u*0.62f,u*0.14f,fl);
        }else if(kind.equals("star")){ // YuPy ic_save/star
            Path p=new Path();
            for(int i=0;i<10;i++){double a=-Math.PI/2+i*Math.PI/5;
                float r=i%2==0?u*0.88f:u*0.38f;
                float x=cx+(float)(Math.cos(a)*r),y=cy+(float)(Math.sin(a)*r);
                if(i==0)p.moveTo(x,y);else p.lineTo(x,y);}
            p.close();cv.drawPath(p,st);
        }else if(kind.equals("trash")){ // YuPy ic_trash
            cv.drawLine(cx-u*0.7f,cy-u*0.55f,cx+u*0.7f,cy-u*0.55f,st);
            cv.drawLine(cx-u*0.3f,cy-u*0.55f,cx-u*0.3f,cy-u*0.85f,st);
            cv.drawLine(cx+u*0.3f,cy-u*0.55f,cx+u*0.3f,cy-u*0.85f,st);
            cv.drawLine(cx-u*0.3f,cy-u*0.85f,cx+u*0.3f,cy-u*0.85f,st);
            Path p=new Path();p.moveTo(cx-u*0.55f,cy-u*0.4f);p.lineTo(cx-u*0.45f,cy+u*0.85f);
            p.lineTo(cx+u*0.45f,cy+u*0.85f);p.lineTo(cx+u*0.55f,cy-u*0.4f);cv.drawPath(p,st);
            cv.drawLine(cx,cy-u*0.15f,cx,cy+u*0.6f,st);
        }else if(kind.equals("camera")){
            cv.drawRoundRect(cx-u*0.9f,cy-u*0.55f,cx+u*0.9f,cy+u*0.7f,u*0.18f,u*0.18f,st);
            cv.drawCircle(cx,cy+u*0.08f,u*0.34f,st);
            cv.drawLine(cx-u*0.35f,cy-u*0.55f,cx-u*0.2f,cy-u*0.85f,st);
            cv.drawLine(cx+u*0.35f,cy-u*0.55f,cx+u*0.2f,cy-u*0.85f,st);
            cv.drawLine(cx-u*0.2f,cy-u*0.85f,cx+u*0.2f,cy-u*0.85f,st);
        }else if(kind.equals("image")){
            cv.drawRoundRect(cx-u*0.85f,cy-u*0.7f,cx+u*0.85f,cy+u*0.7f,u*0.15f,u*0.15f,st);
            cv.drawCircle(cx-u*0.4f,cy-u*0.3f,u*0.16f,fl);
            Path p=new Path();p.moveTo(cx-u*0.85f,cy+u*0.7f);p.lineTo(cx-u*0.15f,cy-u*0.05f);
            p.lineTo(cx+u*0.25f,cy+u*0.35f);p.lineTo(cx+u*0.5f,cy+u*0.1f);
            p.lineTo(cx+u*0.85f,cy+u*0.7f);cv.drawPath(p,st);
        }else if(kind.equals("comment")){
            cv.drawRoundRect(cx-u*0.85f,cy-u*0.7f,cx+u*0.85f,cy+u*0.45f,u*0.3f,u*0.3f,st);
            Path p=new Path();p.moveTo(cx-u*0.4f,cy+u*0.45f);p.lineTo(cx-u*0.4f,cy+u*0.85f);
            p.lineTo(cx+u*0.1f,cy+u*0.45f);cv.drawPath(p,st);
        }else if(kind.equals("layers")){
            for(int i=0;i<3;i++){float y=cy-u*0.45f+i*u*0.45f;
                Path p=new Path();p.moveTo(cx,y-u*0.35f);p.lineTo(cx+u*0.85f,y);
                p.lineTo(cx,y+u*0.35f);p.lineTo(cx-u*0.85f,y);p.close();
                cv.drawPath(p,st);}
        }else if(kind.equals("chevron")){
            Path p=new Path();p.moveTo(cx-u*0.3f,cy-u*0.6f);p.lineTo(cx+u*0.35f,cy);
            p.lineTo(cx-u*0.3f,cy+u*0.6f);cv.drawPath(p,st);
        }else if(kind.equals("refresh")){
            cv.drawArc(cx-u*0.7f,cy-u*0.7f,cx+u*0.7f,cy+u*0.7f,-60,290,false,st);
            Path p=new Path();p.moveTo(cx+u*0.72f,cy-u*0.62f);p.lineTo(cx+u*0.35f,cy-u*0.68f);
            p.lineTo(cx+u*0.62f,cy-u*0.3f);cv.drawPath(p,st);

        }else if(kind.equals("expand")){ // fullscreen corners + diag
            float a=u*0.82f,b=u*0.34f;
            cv.drawLine(cx-a,cy-b,cx-a,cy-a,st);cv.drawLine(cx-a,cy-a,cx-b,cy-a,st);
            cv.drawLine(cx+b,cy-a,cx+a,cy-a,st);cv.drawLine(cx+a,cy-a,cx+a,cy-b,st);
            cv.drawLine(cx+a,cy+b,cx+a,cy+a,st);cv.drawLine(cx+a,cy+a,cx+b,cy+a,st);
            cv.drawLine(cx-b,cy+a,cx-a,cy+a,st);cv.drawLine(cx-a,cy+a,cx-a,cy+b,st);
            cv.drawLine(cx-u*0.3f,cy+u*0.3f,cx+u*0.3f,cy-u*0.3f,st);
        }else if(kind.equals("send")){ // paper plane
            Path p=new Path();p.moveTo(cx-u*0.88f,cy-u*0.1f);
            p.lineTo(cx+u*0.88f,cy-u*0.78f);p.lineTo(cx+u*0.3f,cy+u*0.82f);
            p.lineTo(cx-u*0.05f,cy+u*0.22f);p.close();cv.drawPath(p,st);
            cv.drawLine(cx-u*0.05f,cy+u*0.22f,cx+u*0.88f,cy-u*0.78f,st);
        }else if(kind.equals("stop")){
            cv.drawRoundRect(new RectF(cx-u*0.55f,cy-u*0.55f,
                cx+u*0.55f,cy+u*0.55f),u*0.14f,u*0.14f,fl);
        }else if(kind.equals("down")){ // chevron down
            Path p=new Path();p.moveTo(cx-u*0.6f,cy-u*0.3f);
            p.lineTo(cx,cy+u*0.38f);p.lineTo(cx+u*0.6f,cy-u*0.3f);
            cv.drawPath(p,st);
        }else if(kind.equals("search")){
            cv.drawCircle(cx-u*0.2f,cy-u*0.2f,u*0.56f,st);
            cv.drawLine(cx+u*0.22f,cy+u*0.22f,cx+u*0.82f,cy+u*0.82f,st);
        }else if(kind.equals("download")){
            cv.drawLine(cx,cy-u*0.82f,cx,cy+u*0.3f,st);
            Path ah=new Path();ah.moveTo(cx-u*0.36f,cy-u*0.02f);
            ah.lineTo(cx,cy+u*0.42f);ah.lineTo(cx+u*0.36f,cy-u*0.02f);
            cv.drawPath(ah,st);
            Path tray=new Path();tray.moveTo(cx-u*0.8f,cy+u*0.42f);
            tray.lineTo(cx-u*0.8f,cy+u*0.82f);tray.lineTo(cx+u*0.8f,cy+u*0.82f);
            tray.lineTo(cx+u*0.8f,cy+u*0.42f);cv.drawPath(tray,st);
        }else if(kind.equals("tick")){ // plain check mark
            Path p=new Path();p.moveTo(cx-u*0.72f,cy+u*0.02f);
            p.lineTo(cx-u*0.18f,cy+u*0.58f);p.lineTo(cx+u*0.78f,cy-u*0.58f);
            cv.drawPath(p,st);
        }else if(kind.equals("flask")||kind.equals("lab")){
            Path p=new Path();p.moveTo(cx-u*0.3f,cy-u*0.85f);
            p.lineTo(cx+u*0.3f,cy-u*0.85f);p.lineTo(cx+u*0.16f,cy-u*0.3f);
            p.lineTo(cx+u*0.72f,cy+u*0.62f);
            p.quadTo(cx+u*0.8f,cy+u*0.85f,cx+u*0.52f,cy+u*0.85f);
            p.lineTo(cx-u*0.52f,cy+u*0.85f);
            p.quadTo(cx-u*0.8f,cy+u*0.85f,cx-u*0.72f,cy+u*0.62f);
            p.lineTo(cx-u*0.16f,cy-u*0.3f);p.close();cv.drawPath(p,st);
            cv.drawLine(cx-u*0.42f,cy+u*0.3f,cx+u*0.42f,cy+u*0.3f,st);
            cv.drawCircle(cx-u*0.14f,cy+u*0.58f,u*0.09f,fl);
            cv.drawCircle(cx+u*0.2f,cy+u*0.68f,u*0.07f,fl);
        }else if(kind.equals("rack")||kind.equals("physical")){
            cv.drawRoundRect(new RectF(cx-u*0.62f,cy-u*0.88f,
                cx+u*0.62f,cy+u*0.88f),u*0.1f,u*0.1f,st);
            for(int i=0;i<3;i++){float y=cy-u*0.55f+i*u*0.55f;
                cv.drawLine(cx-u*0.62f,y+u*0.28f,cx+u*0.62f,y+u*0.28f,st);
                cv.drawCircle(cx-u*0.38f,y,u*0.07f,fl);
                cv.drawLine(cx-u*0.05f,y,cx+u*0.38f,y,st);}
        }else if(kind.equals("topology")||kind.equals("route")){
            cv.drawLine(cx-u*0.55f,cy+u*0.55f,cx,cy-u*0.5f,st);
            cv.drawLine(cx,cy-u*0.5f,cx+u*0.55f,cy+u*0.55f,st);
            cv.drawLine(cx-u*0.55f,cy+u*0.55f,cx+u*0.55f,cy+u*0.55f,st);
            cv.drawCircle(cx,cy-u*0.58f,u*0.24f,st);
            cv.drawCircle(cx-u*0.62f,cy+u*0.62f,u*0.24f,st);
            cv.drawCircle(cx+u*0.62f,cy+u*0.62f,u*0.24f,st);
        }else if(kind.equals("port")){
            cv.drawRoundRect(new RectF(cx-u*0.7f,cy-u*0.6f,
                cx+u*0.7f,cy+u*0.6f),u*0.1f,u*0.1f,st);
            for(int i=0;i<4;i++){float x=cx-u*0.42f+i*u*0.28f;
                cv.drawLine(x,cy-u*0.6f,x,cy-u*0.15f,st);}
            cv.drawCircle(cx,cy+u*0.3f,u*0.09f,fl);
        }else if(kind.equals("chip")||kind.equals("model")){
            cv.drawRoundRect(new RectF(cx-u*0.48f,cy-u*0.48f,
                cx+u*0.48f,cy+u*0.48f),u*0.12f,u*0.12f,st);
            cv.drawRoundRect(new RectF(cx-u*0.2f,cy-u*0.2f,
                cx+u*0.2f,cy+u*0.2f),u*0.08f,u*0.08f,st);
            for(int i=-1;i<=1;i++){float o=i*u*0.32f;
                cv.drawLine(cx+o,cy-u*0.48f,cx+o,cy-u*0.82f,st);
                cv.drawLine(cx+o,cy+u*0.48f,cx+o,cy+u*0.82f,st);
                cv.drawLine(cx-u*0.48f,cy+o,cx-u*0.82f,cy+o,st);
                cv.drawLine(cx+u*0.48f,cy+o,cx+u*0.82f,cy+o,st);}
        }else if(kind.equals("cloud")||kind.equals("provider")){
            Path p=new Path();
            p.moveTo(cx-u*0.62f,cy+u*0.55f);
            p.quadTo(cx-u*0.95f,cy+u*0.55f,cx-u*0.88f,cy+u*0.12f);
            p.quadTo(cx-u*0.82f,cy-u*0.28f,cx-u*0.42f,cy-u*0.34f);
            p.quadTo(cx-u*0.3f,cy-u*0.78f,cx+u*0.14f,cy-u*0.78f);
            p.quadTo(cx+u*0.62f,cy-u*0.78f,cx+u*0.66f,cy-u*0.3f);
            p.quadTo(cx+u*0.98f,cy-u*0.2f,cx+u*0.9f,cy+u*0.2f);
            p.quadTo(cx+u*0.85f,cy+u*0.55f,cx+u*0.5f,cy+u*0.55f);
            p.close();cv.drawPath(p,st);
        }else if(kind.equals("paperclip")||kind.equals("attach")){
            Path p=new Path();
            p.moveTo(cx+u*0.42f,cy-u*0.55f);
            p.lineTo(cx-u*0.42f,cy+u*0.3f);
            p.quadTo(cx-u*0.68f,cy+u*0.58f,cx-u*0.4f,cy+u*0.82f);
            p.quadTo(cx-u*0.12f,cy+u*0.98f,cx+u*0.28f,cy+u*0.6f);
            p.lineTo(cx+u*0.72f,cy-u*0.18f);
            p.quadTo(cx+u*0.92f,cy-u*0.55f,cx+u*0.58f,cy-u*0.82f);
            p.quadTo(cx+u*0.24f,cy-u*0.98f,cx-u*0.05f,cy-u*0.66f);
            cv.drawPath(p,st);
        }else if(kind.equals("quote")){
            Path p=new Path();
            p.moveTo(cx-u*0.72f,cy+u*0.62f);p.lineTo(cx-u*0.72f,cy-u*0.3f);
            p.quadTo(cx-u*0.72f,cy-u*0.68f,cx-u*0.34f,cy-u*0.68f);
            p.lineTo(cx-u*0.05f,cy-u*0.68f);
            p.quadTo(cx+u*0.3f,cy-u*0.68f,cx+u*0.3f,cy-u*0.3f);
            p.lineTo(cx+u*0.3f,cy+u*0.25f);
            p.quadTo(cx+u*0.3f,cy+u*0.62f,cx-u*0.05f,cy+u*0.62f);
            p.close();cv.drawPath(p,st);
            cv.drawLine(cx-u*0.45f,cy-u*0.28f,cx+u*0.03f,cy-u*0.28f,st);
            cv.drawLine(cx-u*0.45f,cy+u*0.05f,cx-u*0.05f,cy+u*0.05f,st);
        }else if(kind.equals("warning")){
            Path p=new Path();p.moveTo(cx,cy-u*0.85f);
            p.lineTo(cx+u*0.85f,cy+u*0.68f);p.lineTo(cx-u*0.85f,cy+u*0.68f);
            p.close();cv.drawPath(p,st);
            cv.drawLine(cx,cy-u*0.3f,cx,cy+u*0.22f,st);
            cv.drawCircle(cx,cy+u*0.46f,u*0.08f,fl);
        }else if(kind.equals("info")){
            cv.drawCircle(cx,cy,u*0.82f,st);
            cv.drawCircle(cx,cy-u*0.38f,u*0.09f,fl);
            cv.drawLine(cx,cy-u*0.05f,cx,cy+u*0.48f,st);
        }else if(kind.equals("pin")){
            Path p=new Path();p.moveTo(cx-u*0.55f,cy-u*0.55f);
            p.lineTo(cx+u*0.55f,cy-u*0.55f);p.lineTo(cx+u*0.2f,cy+u*0.1f);
            p.lineTo(cx+u*0.2f,cy+u*0.5f);p.lineTo(cx-u*0.2f,cy+u*0.5f);
            p.lineTo(cx-u*0.2f,cy+u*0.1f);p.close();cv.drawPath(p,st);
            cv.drawLine(cx,cy+u*0.5f,cx,cy+u*0.88f,st);
        }else if(kind.equals("pencil")){
            Path p=new Path();p.moveTo(cx-u*0.62f,cy+u*0.62f);
            p.lineTo(cx-u*0.48f,cy+u*0.1f);p.lineTo(cx+u*0.42f,cy-u*0.8f);
            p.lineTo(cx+u*0.8f,cy-u*0.42f);p.lineTo(cx-u*0.1f,cy+u*0.48f);
            p.close();cv.drawPath(p,st);
            cv.drawLine(cx+u*0.2f,cy-u*0.58f,cx+u*0.58f,cy-u*0.2f,st);
        }else if(kind.equals("filter")){
            Path p=new Path();p.moveTo(cx-u*0.82f,cy-u*0.68f);
            p.lineTo(cx+u*0.82f,cy-u*0.68f);p.lineTo(cx+u*0.18f,cy+u*0.08f);
            p.lineTo(cx+u*0.18f,cy+u*0.78f);p.lineTo(cx-u*0.18f,cy+u*0.55f);
            p.lineTo(cx-u*0.18f,cy+u*0.08f);p.close();cv.drawPath(p,st);
        }else if(kind.equals("shield")){
            Path p=new Path();p.moveTo(cx,cy-u*0.88f);
            p.lineTo(cx+u*0.68f,cy-u*0.58f);p.lineTo(cx+u*0.68f,cy+u*0.12f);
            p.quadTo(cx+u*0.68f,cy+u*0.68f,cx,cy+u*0.9f);
            p.quadTo(cx-u*0.68f,cy+u*0.68f,cx-u*0.68f,cy+u*0.12f);
            p.lineTo(cx-u*0.68f,cy-u*0.58f);p.close();cv.drawPath(p,st);
            Path t=new Path();t.moveTo(cx-u*0.32f,cy);
            t.lineTo(cx-u*0.08f,cy+u*0.3f);t.lineTo(cx+u*0.38f,cy-u*0.32f);
            cv.drawPath(t,st);
        }else if(kind.equals("database")){
            cv.drawOval(new RectF(cx-u*0.68f,cy-u*0.88f,
                cx+u*0.68f,cy-u*0.3f),st);
            Path p=new Path();p.moveTo(cx-u*0.68f,cy-u*0.59f);
            p.lineTo(cx-u*0.68f,cy+u*0.59f);
            p.arcTo(new RectF(cx-u*0.68f,cy+u*0.3f,cx+u*0.68f,cy+u*0.88f),
                180,-180,false);
            p.lineTo(cx+u*0.68f,cy-u*0.59f);cv.drawPath(p,st);
            cv.drawArc(new RectF(cx-u*0.68f,cy-u*0.29f,
                cx+u*0.68f,cy+u*0.29f),0,180,false,st);
        }else if(kind.equals("link")){
            cv.drawRoundRect(new RectF(cx-u*0.88f,cy-u*0.34f,
                cx+u*0.05f,cy+u*0.34f),u*0.34f,u*0.34f,st);
            cv.drawRoundRect(new RectF(cx-u*0.05f,cy-u*0.34f,
                cx+u*0.88f,cy+u*0.34f),u*0.34f,u*0.34f,st);
        }else if(kind.equals("keyboard")){
            cv.drawRoundRect(new RectF(cx-u*0.9f,cy-u*0.55f,
                cx+u*0.9f,cy+u*0.55f),u*0.12f,u*0.12f,st);
            for(int i=0;i<4;i++)for(int j=0;j<2;j++)
                cv.drawCircle(cx-u*0.6f+i*u*0.4f,
                    cy-u*0.22f+j*u*0.4f,u*0.06f,fl);
            cv.drawLine(cx-u*0.35f,cy+u*0.36f,cx+u*0.35f,cy+u*0.36f,st);
        }else if(kind.equals("gauge")){
            cv.drawArc(new RectF(cx-u*0.82f,cy-u*0.82f,
                cx+u*0.82f,cy+u*0.82f),180,180,false,st);
            cv.drawLine(cx,cy+u*0.25f,cx+u*0.5f,cy-u*0.42f,st);
            cv.drawCircle(cx,cy+u*0.25f,u*0.1f,fl);
            cv.drawLine(cx-u*0.82f,cy+u*0.25f,cx+u*0.82f,cy+u*0.25f,st);
        }else if(kind.equals("dhcp")){
            cv.drawCircle(cx-u*0.18f,cy,u*0.62f,st);
            cv.drawOval(new RectF(cx-u*0.44f,cy-u*0.62f,
                cx+u*0.08f,cy+u*0.62f),st);
            cv.drawLine(cx-u*0.8f,cy,cx+u*0.44f,cy,st);
            Path ah=new Path();ah.moveTo(cx+u*0.3f,cy+u*0.42f);
            ah.lineTo(cx+u*0.85f,cy+u*0.42f);ah.lineTo(cx+u*0.62f,cy+u*0.18f);
            cv.drawPath(ah,st);
        }else if(kind.equals("dns")){
            cv.drawRoundRect(new RectF(cx-u*0.62f,cy-u*0.85f,
                cx+u*0.62f,cy+u*0.85f),u*0.1f,u*0.1f,st);
            cv.drawCircle(cx,cy-u*0.3f,u*0.3f,st);
            cv.drawLine(cx-u*0.3f,cy-u*0.3f,cx+u*0.3f,cy-u*0.3f,st);
            cv.drawLine(cx-u*0.35f,cy+u*0.32f,cx+u*0.35f,cy+u*0.32f,st);
            cv.drawLine(cx-u*0.35f,cy+u*0.58f,cx+u*0.12f,cy+u*0.58f,st);
        }else if(kind.equals("help")){
            cv.drawCircle(cx,cy,u*0.82f,st);
            cv.drawArc(new RectF(cx-u*0.3f,cy-u*0.55f,
                cx+u*0.3f,cy+u*0.05f),-200,230,false,st);
            cv.drawLine(cx+u*0.05f,cy-u*0.02f,cx,cy+u*0.22f,st);
            cv.drawCircle(cx,cy+u*0.48f,u*0.08f,fl);
        }else{ // unknown kind: visible fallback, never blank
            cv.drawRoundRect(new RectF(cx-u*0.7f,cy-u*0.7f,cx+u*0.7f,cy+u*0.7f),
                u*0.18f,u*0.18f,st);
            cv.drawCircle(cx,cy,u*0.14f,fl);
        }
    }
}
