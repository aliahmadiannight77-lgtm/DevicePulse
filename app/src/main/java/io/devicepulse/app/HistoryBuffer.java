package io.devicepulse.app;

import java.util.ArrayList;
import java.util.List;

/** Actual foreground samples, with backwards-compatible persisted history. */
final class HistoryBuffer {
    static final long WINDOW_MS=30*60*1000L;
    static final long INTERVAL_MS=5000L;
    static final long MAX_GAP_MS=2*INTERVAL_MS+1000L;
    static final int CAPACITY=361;
    static final class Sample {
        final long time;
        final int battery;
        final float temp,ram,storage,voltage,current;
        Sample(long time,int battery,float temp,float ram,float storage) {
            this(time,battery,temp,ram,storage,Float.NaN,Float.NaN);
        }
        Sample(long time,int battery,float temp,float ram,float storage,float voltage,float current) {
            this.time=time;
            this.battery=battery>=0&&battery<=100?battery:-1;
            this.temp=inRange(temp,-100,150);
            this.ram=inRange(ram,0,100);
            this.storage=inRange(storage,0,100);
            this.voltage=inRange(voltage,0.001f,30);
            this.current=inRange(current,-100000,100000);
        }
        float value(int metric) {
            switch(metric){
                case 0:return battery<0?Float.NaN:battery;
                case 1:return temp;
                case 2:return ram;
                case 3:return storage;
                case 4:return voltage;
                case 5:return current;
                default:return Float.NaN;
            }
        }
    }
    static float inRange(float v,float min,float max){return Float.isFinite(v)&&v>=min&&v<=max?v:Float.NaN;}
    static float preciseUsage(long total,long available){
        return total<=0||available<0?Float.NaN:(float)(100.0*(total-Math.min(total,available))/total);
    }
    private final ArrayList<Sample> values=new ArrayList<>();
    void add(Sample s) {
        if(!values.isEmpty()){
            long previous=values.get(values.size()-1).time;
            if(s.time<previous)values.clear();
            else if(s.time-previous<INTERVAL_MS-250)return;
        }
        values.add(s);
        prune(s.time);
    }
    void prune(long now) {
        while(!values.isEmpty() && (values.get(0).time<now-WINDOW_MS || values.get(0).time>now || values.size()>CAPACITY)) values.remove(0);
    }
    List<Sample> view(long now) {
        prune(now);return new ArrayList<>(values);
    }
    void clear(){values.clear();}
    String serialize(){
        StringBuilder out=new StringBuilder();
        for(Sample s:values)out.append(s.time).append(',').append(s.battery).append(',').append(s.temp).append(',').append(s.ram).append(',').append(s.storage).append(',').append(s.voltage).append(',').append(s.current).append('\n');
        return out.toString();
    }
    void restore(String input,long now){
        clear();
        if(input==null||input.length()>100000)return;
        for(String row:input.split("\\n")){
            try {
                String[] fields=row.split(",");
                if(fields.length!=5&&fields.length!=7)continue;
                long time=Long.parseLong(fields[0]);
                if(time<now-WINDOW_MS || time>now)continue;
                int battery=Integer.parseInt(fields[1]);
                if(battery< -1||battery>100)continue;
                float temp=Float.parseFloat(fields[2]),ram=Float.parseFloat(fields[3]),storage=Float.parseFloat(fields[4]);
                float voltage=fields.length==7?Float.parseFloat(fields[5]):Float.NaN;
                float current=fields.length==7?Float.parseFloat(fields[6]):Float.NaN;
                add(new Sample(time,battery,temp,ram,storage,voltage,current));
            }catch(RuntimeException ignored){}
        }
        prune(now);
    }
    String csv(long now){
        prune(now);
        StringBuilder out=new StringBuilder("timestamp_ms,battery_percent,battery_celsius,ram_used_percent,storage_used_percent,battery_voltage_v,battery_current_ma\n");
        for(Sample s:values){
            out.append(s.time);
            for(int metric=0;metric<6;metric++){
                float value=s.value(metric);
                out.append(',');
                if(Float.isFinite(value))out.append(metric==0?Integer.toString((int)value):Float.toString(value));
            }
            out.append('\n');
        }
        return out.toString();
    }
}
