package io.devicepulse.app;

/** Pure calculation tests: no Android runtime or fabricated sensor data. */
public final class DeviceStatsTest {
    private static void equal(Object expected,Object actual) {
        if(!expected.equals(actual))throw new AssertionError("Expected "+expected+" but got "+actual);
    }
    public static void main(String[] args) {
        equal(89,DeviceStats.usage(100,11));
        equal(75,DeviceStats.usage(100,25));
        equal(0,DeviceStats.usage(100,100));
        equal(100,DeviceStats.usage(100,0));
        equal(0,DeviceStats.usage(100,110));
        equal(-1,DeviceStats.usage(0,0));
        equal(-1,DeviceStats.usage(100,-1));
        equal("—",DeviceStats.percentLabel(-1));
        equal("51%",DeviceStats.percentLabel(51));
        equal("1.8 GB",DeviceStats.bytes(1800000000L));
        equal("1.4 GB / 1.8 GB",DeviceStats.usageText(1800000000L,400000000L));
        equal("Unavailable",DeviceStats.usageText(-1,-1));
        equal("32 °C",DeviceStats.temperatureLabel(32));
        equal("—",DeviceStats.temperatureLabel(Float.NaN));
        System.out.println("14 DevicePulse calculation checks passed");
    }
}
