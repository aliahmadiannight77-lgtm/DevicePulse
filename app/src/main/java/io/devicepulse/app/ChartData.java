package io.devicepulse.app;

import java.util.ArrayList;
import java.util.List;

/** Shared pure calculation layer, independent from drawing and Android APIs. */
final class ChartData {
    static final class Point {
        final long time;
        final float value;
        Point(long time,float value){this.time=time;this.value=value;}
    }
    final List<Point> points=new ArrayList<>();
    final long start,end;
    float min=Float.NaN,max=Float.NaN,average=Float.NaN,latest=Float.NaN;
    float lower,upper,step;
    int count;
    ChartData(List<HistoryBuffer.Sample> samples,int metric,long now,long window){this(samples,metric,now,window,false);}
    ChartData(List<HistoryBuffer.Sample> samples,int metric,long now,long window,boolean detailScale){
        end=now;start=now-window;
        double total=0;
        for(HistoryBuffer.Sample s:samples){
            if(s.time<start||s.time>end)continue;
            float v=s.value(metric);points.add(new Point(s.time,v));
            if(!Float.isFinite(v))continue;
            min=count==0?v:Math.min(min,v);max=count==0?v:Math.max(max,v);
            latest=v;total+=v;count++;
        }
        if(count>0)average=(float)(total/count);
        boolean percent=metric==0||metric==2||metric==3;
        if(percent&&(!detailScale||count==0)){lower=0;upper=100;step=25;return;}
        if(count==0){lower=metric==5?-1000:0;upper=metric==1?50:metric==4?5:1000;step=(upper-lower)/4;return;}
        float resolution=percent?(metric==0?1:0.1f):metric==1?0.5f:metric==4?0.01f:10;
        float range=Math.max(max-min,resolution*4);
        float centre=(max+min)/2;
        step=niceStep(range/4);
        lower=(float)Math.floor((centre-range/2)/step)*step;
        upper=(float)Math.ceil((centre+range/2)/step)*step;
        if(percent){lower=Math.max(0,lower);upper=Math.min(100,upper);}
        if(upper<=lower)upper=lower+step;
    }
    static float niceStep(float target){
        double power=Math.pow(10,Math.floor(Math.log10(target))),scaled=target/power;
        return (float)((scaled<=1?1:scaled<=2?2:scaled<=5?5:10)*power);
    }
    Point nearest(long time){
        Point best=null;long distance=Long.MAX_VALUE;
        for(Point p:points){
            if(!Float.isFinite(p.value))continue;
            long delta=Math.abs(p.time-time);
            if(delta<distance){distance=delta;best=p;}
        }
        // Never snap across an unobserved gap.
        return distance<=HistoryBuffer.MAX_GAP_MS?best:null;
    }
    static boolean connected(Point previous,Point next){
        return previous!=null&&Float.isFinite(previous.value)&&Float.isFinite(next.value)
                &&next.time>previous.time&&next.time-previous.time<=HistoryBuffer.MAX_GAP_MS;
    }
}
