package com.yuez.yutracer;

// Device placement state machine (mobile flow): tapping a model in the
// tray only SELECTS it; the device is created when the user taps the
// canvas. Pure logic so JVM tests can verify it without Android.
class Placement {
    DevType type=null; String model=""; boolean continuous=false;
    void select(DevType t,String m){type=t;model=m==null?"":m;}
    void cancel(){type=null;model="";}
    boolean hasPending(){return type!=null;}
    boolean isSelected(DevType t,String m){
        return type==t&&model.equals(m==null?"":m);}
    // Called after a device was placed at the tapped canvas point.
    // Returns true if placement mode stays active (continuous placing).
    boolean afterPlace(){
        if(continuous&&type!=null)return true;
        cancel();return false;
    }
    String hint(){
        if(type==null)return "";
        return "已选 "+(model.length()>0?model:"设备")+"，点击画布放置";
    }
}
