package io.devicepulse.app;

import java.util.ArrayList;
import java.util.List;

/** Bounded, locally stored foreground samples; never invents measurements. */
final class HistoryBuffer {
    static final long WINDOW_MS=30*60*1000L;
    static final long INTERVAL_MS=5000L;
    static final int CAPACITY=361;
    static final class Sample {
        final long time;
        final int battery, ram, storage;
        final float temp;
        Sample(long time,int battery,float temp,int ram,int storage) {
            this.time=time;this.battery=battery;this.temp=temp;this.ram=ram;this.storage=storage;
        }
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
        for(Sample s:values)out.append(s.time).append(',').append(s.battery).append(',').append(s.temp).append(',').append(s.ram).append(',').append(s.storage).append('\n');
        return out.toString();
    }
    void restore(String input,long now){
        clear();
        if(input==null||input.length()>100000)return;
        for(String row:input.split("\\n")){
            try {
                String[] fields=row.split(",");
                if(fields.length!=5)continue;
                long time=Long.parseLong(fields[0]);
                if(time<now-WINDOW_MS || time>now)continue;
                int battery=Integer.parseInt(fields[1]),ram=Integer.parseInt(fields[3]),storage=Integer.parseInt(fields[4]);
                float temp=Float.parseFloat(fields[2]);
                if(battery< -1||battery>100||ram< -1||ram>100||storage< -1||storage>100||(!Float.isNaN(temp)&&(!Float.isFinite(temp)||temp< -100||temp>150)))continue;
                add(new Sample(time,battery,temp,ram,storage));
            }catch(RuntimeException ignored){}
        }
        prune(now);
    }
    String csv(long now){
        prune(now);
        StringBuilder out=new StringBuilder("timestamp_ms,battery_percent,battery_celsius,ram_used_percent,storage_used_percent\n");
        for(Sample s:values){
            out.append(s.time).append(',')
                .append(s.battery<0?"":Integer.toString(s.battery)).append(',')
                .append(Float.isNaN(s.temp)?"":Float.toString(s.temp)).append(',')
                .append(s.ram<0?"":Integer.toString(s.ram)).append(',')
                .append(s.storage<0?"":Integer.toString(s.storage)).append('\n');
        }
        return out.toString();
    }
}
