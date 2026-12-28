package io.devicepulse.app;

import java.util.ArrayList;
import java.util.List;

public final class ChartDataTest {
    private static int count=0;
    private static void check(boolean yes){if(!yes)throw new AssertionError("Check "+(count+1));count++;}
    private static boolean near(float a,float b){return Math.abs(a-b)<0.0002f;}
    public static void main(String[] args){
        long t=1000000;HistoryBuffer history=new HistoryBuffer();
        history.restore(t+",51,32.5,72,89\n",t);
        HistoryBuffer.Sample old=history.view(t).get(0);
        check(old.battery==51&&old.ram==72&&Float.isNaN(old.voltage)&&Float.isNaN(old.current));
        history.add(new HistoryBuffer.Sample(t+5000,50,32.8f,72.359f,89.025f,3.892f,-231.5f));
        history.add(new HistoryBuffer.Sample(t+10000,49,33.2f,70.123f,89.031f,3.901f,Float.NaN));
        history.add(new HistoryBuffer.Sample(t+30000,48,33.1f,70.0f,89.0f,3.81f,100));
        HistoryBuffer restored=new HistoryBuffer();restored.restore(history.serialize(),t+30000);
        List<HistoryBuffer.Sample> values=restored.view(t+30000);
        check(values.size()==4);check(near(values.get(1).ram,72.359f));check(near(values.get(1).voltage,3.892f));check(near(values.get(1).current,-231.5f));
        ChartData voltage=new ChartData(values,4,t+30000,60000);
        check(voltage.count==3);check(near(voltage.min,3.81f));check(near(voltage.max,3.901f));check(near(voltage.latest,3.81f));check(near(voltage.average,(3.892f+3.901f+3.81f)/3));check(voltage.lower<=voltage.min&&voltage.upper>=voltage.max&&voltage.step>0);
        ChartData charge=new ChartData(values,0,t+30000,60000);
        check(charge.lower==0&&charge.upper==100&&charge.count==4);
        ChartData detail=new ChartData(values,2,t+30000,60000,true);check(detail.lower<=detail.min&&detail.upper>=detail.max&&detail.upper-detail.lower<10);
        ChartData current=new ChartData(values,5,t+30000,60000);
        check(current.count==2&&near(current.min,-231.5f)&&near(current.max,100));check(current.lower<=current.min&&current.upper>=current.max);
        check(!ChartData.connected(current.points.get(1),current.points.get(2)));
        check(!ChartData.connected(voltage.points.get(2),voltage.points.get(3)));
        check(ChartData.connected(voltage.points.get(1),voltage.points.get(2)));
        check(voltage.nearest(t+10000).time==t+10000);
        check(voltage.nearest(t-100000)==null);
        check(near(HistoryBuffer.preciseUsage(10000,2764),72.36f));check(Float.isNaN(HistoryBuffer.preciseUsage(0,0)));check(HistoryBuffer.preciseUsage(100,110)==0);
        ChartData onlyRecent=new ChartData(values,4,t+30000,10000);check(onlyRecent.count==1&&near(onlyRecent.average,3.81f));
        ChartData empty=new ChartData(new ArrayList<>(),1,t,60000);check(empty.count==0&&Float.isNaN(empty.latest)&&empty.upper>empty.lower);
        check(restored.csv(t+30000).contains("battery_voltage_v,battery_current_ma"));
        check(restored.csv(t+30000).contains("3.892,-231.5"));
        check(Float.isNaN(new HistoryBuffer.Sample(t,120,1000,101,-1,-1,Float.POSITIVE_INFINITY).value(0)));
        System.out.println(count+" enhanced chart checks passed");
    }
}
