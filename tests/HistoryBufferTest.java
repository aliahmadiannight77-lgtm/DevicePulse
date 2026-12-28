package io.devicepulse.app;

public final class HistoryBufferTest {
    private static void equal(Object expected,Object actual){
        if(!expected.equals(actual))throw new AssertionError("Expected "+expected+" got "+actual);
    }
    public static void main(String[] args){
        long now=10_000_000L;
        HistoryBuffer h=new HistoryBuffer();
        h.add(new HistoryBuffer.Sample(now,50,32.5f,75,89));
        equal(1,h.view(now).size());
        h.add(new HistoryBuffer.Sample(now+1000,51,33,74,89));
        equal(1,h.view(now+1000).size());
        h.add(new HistoryBuffer.Sample(now+5000,51,33,74,89));
        equal(2,h.view(now+5000).size());
        HistoryBuffer restored=new HistoryBuffer();restored.restore(h.serialize(),now+5000);
        equal(2,restored.view(now+5000).size());
        equal(33.0f,restored.view(now+5000).get(1).temp);
        equal(51,restored.view(now+5000).get(1).battery);
        restored.add(new HistoryBuffer.Sample(now+10000,-1,Float.NaN,-1,-1));
        equal(true,restored.csv(now+10000).contains((now+10000)+",,,,,,\n"));
        restored.prune(now+HistoryBuffer.WINDOW_MS+20000);
        equal(0,restored.view(now+HistoryBuffer.WINDOW_MS+20000).size());
        h.add(new HistoryBuffer.Sample(now-5000,42,30,20,40));
        equal(1,h.view(now-5000).size());
        h.clear();equal(0,h.view(now).size());
        restored.restore("malformed\n"+now+",101,30,33,44",now);equal(0,restored.view(now).size());
        equal(4.0,DeviceStats.instantPowerWatts(1000000,4000));
        equal(-2.0,DeviceStats.instantPowerWatts(-500000,4000));
        equal("32.5 °C",DeviceStats.preciseTemperatureLabel(32.5f));
        equal("Unavailable",DeviceStats.bandwidthLabel(0));
        equal("72.0 Mbps",DeviceStats.bandwidthLabel(72000));
        System.out.println("16 additional history and precision checks passed");
    }
}
