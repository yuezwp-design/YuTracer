package com.yuez.yutracer;
import android.content.Context;
import android.graphics.*;
import android.view.View;
import java.util.*;

// v2.3 lab topology diagram: renders the lab preset (devices, names,
// IPs, port labels, links, segment labels) as a clean ~180dp figure
// at the top of the guide. Tap opens the topology; fullscreen zooms.
class LabDiagram extends View {
    Project p; boolean dark=false;
    int textColor=0xFF1A2332,mutedColor=0xFF6B7A8D,lineColor=0xFF5A697D;
    int segColor=0xFF3B7DD8,bgColor=0xFFFFFFFF;
    float zoom=1f,panX=0,panY=0;
    LabDiagram(Context c,Project p){super(c);this.p=p;}
    int layerRows(){
        int top=0,mid=0,bot=0;
        if(p!=null)for(Device d:p.devices){
            if(d.type==DevType.ROUTER||d.type==DevType.ASA||d.type==DevType.CLOUD
                ||d.type==DevType.WIRELESS)top++;
            else if(d.type==DevType.SWITCH||d.type==DevType.HUB
                ||d.type==DevType.AP)mid++;
            else bot++;}
        int botRows=bot==0?0:(bot+3)/4;
        return (top>0?1:0)+(mid>0?1:0)+botRows;
    }
    protected void onMeasure(int w,int h){
        int width=MeasureSpec.getSize(w);
        // height grows with rows/device count: 10-device VLAN lab
        // (switch row + 2 PC rows) no longer squeezes into 180dp
        int want=(int)(dp(34)+layerRows()*dp(88));
        int height=MeasureSpec.getMode(h)==MeasureSpec.EXACTLY
            ?MeasureSpec.getSize(h):Math.max((int)dp(170),want);
        setMeasuredDimension(width,height);
    }
    float dp(float v){return v*getResources().getDisplayMetrics().density;}
    protected void onDraw(Canvas cv){
        super.onDraw(cv);
        cv.drawColor(bgColor);
        if(p==null||p.devices.isEmpty())return;
        // auto-layout: layered by role, spread across full width so
        // preset coordinates never crowd labels (fullscreen = zoom
        // of the same layout, consistent).
        HashMap<Integer,float[]> pos=new HashMap<Integer,float[]>();
        ArrayList<Device> top=new ArrayList<Device>(),mid=new ArrayList<Device>(),
            bot=new ArrayList<Device>();
        for(Device d:p.devices){
            if(d.type==DevType.ROUTER||d.type==DevType.ASA||d.type==DevType.CLOUD
                ||d.type==DevType.WIRELESS)top.add(d);
            else if(d.type==DevType.SWITCH||d.type==DevType.HUB
                ||d.type==DevType.AP)mid.add(d);
            else bot.add(d);}
        float W=getWidth(),H=getHeight();
        float cx=W/2+panX;
        int rows=(top.isEmpty()?0:1)+(mid.isEmpty()?0:1)
            +(bot.isEmpty()?0:(bot.size()>4?2:1));
        float rowGap=rows<=1?0:Math.min(dp(104),(H-dp(88))/Math.max(1,rows-1));
        float y0=H/2-rowGap*(rows-1)/2-dp(8)+panY;
        int row=0;
        float minSpacing=1e9f;
        ArrayList<ArrayList<Device>> layers=new ArrayList<ArrayList<Device>>();
        if(!top.isEmpty())layers.add(top);
        if(!mid.isEmpty())layers.add(mid);
        if(bot.size()>4){
            // group terminals by parent switch/router, fill column-wise
            // so each switch's PCs sit under it (VLAN lab: PC0/PC4 under
            // Switch0 left, PC2/PC6 under Switch1 right), links short.
            final HashMap<Integer,Integer> parentIdx=new HashMap<Integer,Integer>();
            ArrayList<Device> parents=new ArrayList<Device>();
            parents.addAll(top);parents.addAll(mid);
            for(Device d:bot){int pi=parents.size();
                for(Link l:p.links){int other=l.aDev==d.id?l.bDev:l.bDev==d.id?l.aDev:-1;
                    if(other>=0)for(int i=0;i<parents.size();i++)
                        if(parents.get(i).id==other)pi=Math.min(pi,i);}
                parentIdx.put(d.id,pi);}
            Collections.sort(bot,(a,b)->{int c=parentIdx.get(a.id)-parentIdx.get(b.id);
                return c!=0?c:a.name.compareTo(b.name);});
            int botRows=(bot.size()+3)/4,cols=(bot.size()+botRows-1)/botRows;
            Device[][] grid=new Device[botRows][cols];
            for(int i=0;i<bot.size();i++)grid[i%botRows][i/botRows]=bot.get(i);
            for(int r=0;r<botRows;r++){ArrayList<Device> layer=new ArrayList<Device>();
                for(int c=0;c<cols;c++)if(grid[r][c]!=null)layer.add(grid[r][c]);
                layers.add(layer);}
        }
        else if(!bot.isEmpty())layers.add(bot);
        for(ArrayList<Device> layer:layers){
            float spacing=layer.size()<=1?0
                :Math.min(dp(150),(W-dp(76))/Math.max(1,layer.size()-1));
            boolean lastBot=row==layers.size()-1&&layers.size()>=3
                &&layer.size()>1;
            // last terminal row: narrower + staggered so its links
            // pass between the row above AND stay inside the figure
            if(lastBot)spacing*=0.80f;
            if(layer.size()>1)minSpacing=Math.min(minSpacing,spacing);
            float stagger=lastBot?spacing*0.24f:0;
            float x0=cx-spacing*(layer.size()-1)/2+stagger;
            for(int i=0;i<layer.size();i++)
                pos.put(layer.get(i).id,new float[]{x0+i*spacing,y0+row*rowGap});
            row++;}
        if(minSpacing==1e9f)minSpacing=dp(150);
        boolean dense=p.devices.size()>8&&H<dp(340);
        float iconSize=Math.max(dp(24),Math.min(dp(40),
            Math.min(minSpacing*0.44f,rowGap>0?rowGap*0.40f:dp(40))))*zoom;
        Engine eng=new Engine(p);
        Paint line=new Paint(Paint.ANTI_ALIAS_FLAG);
        line.setColor(lineColor);line.setStrokeWidth(dp(1.4f));
        line.setStyle(Paint.Style.STROKE);
        Paint dash=new Paint(line);
        dash.setPathEffect(new DashPathEffect(new float[]{dp(5),dp(4)},0));
        Paint tp=new Paint(Paint.ANTI_ALIAS_FLAG);
        tp.setTextAlign(Paint.Align.CENTER);
        // links + port labels + segment labels
        HashSet<String> segs=new HashSet<String>();
        ArrayList<float[]> segsXY=new ArrayList<float[]>();
        ArrayList<Boolean> segsDash=new ArrayList<Boolean>();
        ArrayList<Object[]> portLabels=new ArrayList<Object[]>();
        for(Link l:p.links){
            Device a=p.dev(l.aDev),b=p.dev(l.bDev);
            if(a==null||b==null)continue;
            float[] pa=pos.get(a.id),pb=pos.get(b.id);
            if(pa==null||pb==null)continue;
            float ax=pa[0],ay=pa[1],bx=pb[0],by=pb[1];
            cv.drawLine(ax,ay,bx,by,l.cable.equals("cross")?dash:line);
            segsXY.add(new float[]{ax,ay,bx,by});
            segsDash.add(l.cable.equals("cross"));
            boolean up=eng.linkUp(l);
            Paint dot=new Paint(Paint.ANTI_ALIAS_FLAG);
            dot.setColor(up?0xFF1E7A46:0xFF64748C);
            for(float[] pt:new float[][]{
                    {ax+(bx-ax)*0.16f,ay+(by-ay)*0.16f},
                    {ax+(bx-ax)*0.84f,ay+(by-ay)*0.84f}}){
                cv.drawCircle(pt[0],pt[1],dp(3.4f),dot);
                Paint ring=new Paint(Paint.ANTI_ALIAS_FLAG);
                ring.setStyle(Paint.Style.STROKE);ring.setColor(bgColor);
                ring.setStrokeWidth(dp(1.2f));
                cv.drawCircle(pt[0],pt[1],dp(3.4f),ring);
            }
            tp.setColor(mutedColor);tp.setTextSize(dp(8.5f));
            tp.setTypeface(Typeface.DEFAULT);
            float dx=bx-ax,dy=by-ay,len=Math.max(1,(float)Math.hypot(dx,dy));
            float px=-dy/len*dp(13),py=dx/len*dp(13);
            // outward: away from diagram centre
            float mx0=(ax+bx)/2,my0=(ay+by)/2;
            if((mx0+px-cx)*(mx0-cx)+(my0+py-H/2)*(my0-H/2)<0){px=-px;py=-py;}
            // secondary (terminal-side) port labels hidden when dense;
            // switch/router port stays so trunk/access ports readable
            // stagger along the link by port number so converging
            // labels (Fa0/1..Fa0/4 at one switch) don't stack
            // fixed distance from the switch/router end (not a
            // fraction): bottom-row links pass the top row, so a
            // fractional label would land on another device
            float stagA=Math.min(0.62f,
                (dp(48)+((portNum(l.aIf)-1)%4)*dp(11))/len);
            float stagB=Math.max(0.38f,1f-
                (dp(48)+((portNum(l.bIf)-1)%4)*dp(11))/len);
            if(!a.isEnd()&&len>dp(64))
                portLabels.add(new Object[]{PortPicker.shortName(l.aIf),
                    ax+dx*stagA+px*1.35f,ay+dy*stagA+py*1.35f});
            if(!b.isEnd()&&len>dp(64))
                portLabels.add(new Object[]{PortPicker.shortName(l.bIf),
                    ax+dx*stagB+px*1.35f,ay+dy*stagB+py*1.35f});
            // segment label once per network, at link midpoint
            String seg=segmentOf(a,l.aIf);
            if(seg.length()==0)seg=segmentOf(b,l.bIf);
            if(seg.length()>0&&!dense&&segs.add(seg)){
                tp.setColor(segColor);tp.setTextSize(dp(9));
                tp.setTypeface(Typeface.DEFAULT_BOLD);
                float mx=(ax+bx)/2+px*2.1f,my=(ay+by)/2+py*2.1f;
                Paint halo=new Paint(Paint.ANTI_ALIAS_FLAG);
                halo.setColor(bgColor);
                float w=tp.measureText(seg);
                cv.drawRoundRect(new RectF(mx-w/2-dp(4),my-dp(16),
                    mx+w/2+dp(4),my-dp(3)),dp(4),dp(4),halo);
                cv.drawText(seg,mx,my-dp(5),tp);
            }
        }
        // devices: icons + text-sized halos first
        float icon=iconSize;
        ArrayList<Object[]> devLabels=new ArrayList<Object[]>();
        for(Device d:p.devices){
            float[] pp=pos.get(d.id);if(pp==null)continue;
            float x=pp[0],y=pp[1];
            Icons.draw(cv,d.type,x,y,icon,dark);
            Iface f=d.isEnd()?d.firstIpIface():null;
            String ip=f!=null?f.ip:(d.isEnd()&&d.pcMode.equals("dhcp")?"DHCP":"");
            tp.setTextSize(dp(minSpacing<dp(84)?10f:10.5f));
            tp.setTypeface(Typeface.DEFAULT_BOLD);
            float halfW=tp.measureText(d.name)/2+dp(4);
            if(ip.length()>0){
                tp.setTextSize(dp(minSpacing<dp(84)?8f:8.5f));
                tp.setTypeface(Typeface.DEFAULT);
                halfW=Math.max(halfW,tp.measureText(ip)/2+dp(4));}
            halfW=Math.min(halfW,dp(42));
            Paint halo=new Paint(Paint.ANTI_ALIAS_FLAG);halo.setColor(bgColor);
            cv.drawRoundRect(new RectF(x-halfW,y+icon/2+dp(2),
                x+halfW,y+icon/2+dp(27)),dp(4),dp(4),halo);
            devLabels.add(new Object[]{d.name,ip,x,y});
        }
        // redraw links (trimmed to icon edges) over the halos so a
        // bottom-row link stays visibly continuous to its switch
        for(int i=0;i<segsXY.size();i++){
            float[] sg=segsXY.get(i);
            float dx=sg[2]-sg[0],dy=sg[3]-sg[1];
            float len=Math.max(1,(float)Math.hypot(dx,dy));
            float trim=Math.min(icon/2+dp(2),len*0.4f);
            float ux=dx/len,uy=dy/len;
            cv.drawLine(sg[0]+ux*trim,sg[1]+uy*trim,
                sg[2]-ux*trim,sg[3]-uy*trim,segsDash.get(i)?dash:line);}
        for(Object[] dl:devLabels){
            float x=(Float)dl[2],y=(Float)dl[3];
            tp.setColor(textColor);tp.setTextSize(dp(minSpacing<dp(84)?10f:10.5f));
            tp.setTypeface(Typeface.DEFAULT_BOLD);
            cv.drawText((String)dl[0],x,y+icon/2+dp(13),tp);
            String ip=(String)dl[1];
            if(ip.length()>0){
                tp.setColor(mutedColor);
                tp.setTextSize(dp(minSpacing<dp(84)?8f:8.5f));
                tp.setTypeface(Typeface.DEFAULT);
                cv.drawText(ip,x,y+icon/2+dp(24),tp);}}
        // port labels last, above device name halos, with own halo
        tp.setColor(mutedColor);tp.setTextSize(dp(8.5f));
        tp.setTypeface(Typeface.DEFAULT);
        for(Object[] pl:portLabels){
            String t=(String)pl[0];
            float lx=(Float)pl[1],ly=(Float)pl[2];
            float w=tp.measureText(t);
            Paint halo=new Paint(Paint.ANTI_ALIAS_FLAG);
            halo.setColor(bgColor);
            cv.drawRoundRect(new RectF(lx-w/2-dp(2),ly-dp(9),
                lx+w/2+dp(2),ly+dp(2.5f)),dp(3),dp(3),halo);
            cv.drawText(t,lx,ly,tp);}
    }
    int portNum(String ifName){
        int n=0;for(char c:ifName.toCharArray())if(c>='0'&&c<='9')n=n*10+(c-'0');
        return n;}
    String segmentOf(Device d,String ifName){
        Iface f=d.iface(ifName);
        if(f==null||!f.hasIp())return "";
        return Ip.network(f.ip,f.mask)+"/"+Ip.prefixLen(f.mask);
    }
}
