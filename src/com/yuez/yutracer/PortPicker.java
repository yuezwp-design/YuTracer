package com.yuez.yutracer;
import java.util.*;

// PT-style cable port selection: pure state machine + port catalogue.
// idle -> pick first device -> pick its port -> pick second device ->
// pick its port -> link created with exact ports.
class PortPicker {
    static class Port {
        String name, shortName, occupiedBy="", reason="";
        boolean up=true, occupied=false, compatible=true;
    }
    static final int IDLE=0, FIRST_PORT=1, SECOND_DEV=2, SECOND_PORT=3, DONE=4;
    int state=IDLE;
    String cable="auto";
    int firstDev=-1, secondDev=-1;
    String firstPort="", secondPort="";

    void start(String cableKind){cable=cableKind;state=IDLE;
        firstDev=secondDev=-1;firstPort=secondPort="";}
    void cancel(){state=IDLE;firstDev=secondDev=-1;firstPort=secondPort="";}

    // Tap a device. Returns error string or "" (state advanced).
    String tapDevice(Project p,Device d){
        if(state==IDLE){firstDev=d.id;state=FIRST_PORT;return "";}
        if(state==SECOND_DEV){
            if(d.id==firstDev)return "不能连接设备自身，点另一台设备";
            secondDev=d.id;state=SECOND_PORT;return "";
        }
        return "先选择端口";
    }
    // Choose a port on the current device. Returns error or "".
    String choosePort(Project p,String portName){
        int devId=state==FIRST_PORT?firstDev:(state==SECOND_PORT?secondDev:-1);
        if(devId<0)return "先点一台设备";
        Device d=p.dev(devId);if(d==null)return "设备不存在";
        for(Port port:ports(p,d,cable)){
            if(!port.name.equals(portName))continue;
            if(port.occupied)return port.shortName+" 已被 "+port.occupiedBy+" 占用";
            if(!port.compatible)return port.reason;
            if(state==FIRST_PORT){firstPort=portName;state=SECOND_DEV;}
            else{secondPort=portName;state=DONE;}
            return "";
        }
        return "端口不存在";
    }
    Link buildLink(Project p){
        if(state!=DONE)return null;
        Device a=p.dev(firstDev),b=p.dev(secondDev);
        if(a==null||b==null)return null;
        String kind=cable.equals("auto")
            ?(firstPort.startsWith("Serial")&&secondPort.startsWith("Serial")
                ?"serial":Engine.autoCable(a,b)):cable;
        return new Link(p.nextId++,a.id,firstPort,b.id,secondPort,kind);
    }

    static boolean isConsolePort(String n){return n.equals("Console")||n.equals("RS232");}
    static boolean isSerialPort(String n){return n.startsWith("Serial");}
    static String shortName(String n){
        return n.replace("GigabitEthernet","Gi").replace("FastEthernet","Fa")
            .replace("Serial","Se");}
    // All ports of a device for the chosen cable, with state + compatibility.
    static ArrayList<Port> ports(Project p,Device d,String cable){
        ArrayList<Port> out=new ArrayList<Port>();
        for(Iface f:d.ifaces){
            if(f.parent.length()>0||f.name.startsWith("Vlan"))continue;
            if(f.name.startsWith("Dot11")||f.name.startsWith("Wireless"))continue;
            Port port=new Port();port.name=f.name;port.shortName=shortName(f.name);
            port.up=f.up;
            Link l=p.linkOf(d.id,f.name);
            if(l!=null){port.occupied=true;
                Device other=p.dev(l.aDev==d.id?l.bDev:l.aDev);
                port.occupiedBy=other!=null?other.name:"?";}
            if("console".equals(cable)){port.compatible=false;
                port.reason="控制线仅接管理口";}
            else if("serial".equals(cable)&&!isSerialPort(f.name)){
                port.compatible=false;port.reason="串行线仅接 Serial";}
            else if(!"serial".equals(cable)&&isSerialPort(f.name)){
                port.compatible=false;port.reason="仅串行线可用";}
            out.add(port);
        }
        // management ports (PT: router/switch Console, end device RS232)
        if(d.type==DevType.ROUTER||d.type==DevType.SWITCH||d.type==DevType.ASA||d.isEnd()){
            Port port=new Port();
            port.name=d.isEnd()?"RS232":"Console";port.shortName=port.name;port.up=true;
            Link l=p.linkOf(d.id,port.name);
            if(l!=null){port.occupied=true;
                Device other=p.dev(l.aDev==d.id?l.bDev:l.aDev);
                port.occupiedBy=other!=null?other.name:"?";}
            if(!"console".equals(cable)){port.compatible=false;
                port.reason="管理口·仅控制线";}
            out.add(port);
        }
        return out;
    }
    static boolean hasFreeCompatible(Project p,Device d,String cable){
        for(Port port:ports(p,d,cable))
            if(!port.occupied&&port.compatible)return true;
        return false;
    }
}
