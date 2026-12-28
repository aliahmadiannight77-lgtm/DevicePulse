package io.devicepulse.app;

import android.app.ActivityManager;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Environment;
import android.os.StatFs;
import java.util.Locale;

final class DeviceStats {
    static final class Snapshot {
        int batteryPercent = -1;
        int batteryStatus = BatteryManager.BATTERY_STATUS_UNKNOWN;
        int plug = 0;
        int health = BatteryManager.BATTERY_HEALTH_UNKNOWN;
        float temperature = Float.NaN;
        int voltage = -1;
        String technology = "";
        long remainingMs = -1;
        long storageTotal = -1, storageAvailable = -1;
        long ramTotal = -1, ramAvailable = -1;
        String model = Build.MODEL, android = Build.VERSION.RELEASE, build = Build.DISPLAY;

        boolean charging() { return batteryStatus == BatteryManager.BATTERY_STATUS_CHARGING; }
        String state() {
            if (batteryStatus == BatteryManager.BATTERY_STATUS_FULL) return "Full";
            if (charging()) return "Charging";
            if (batteryStatus == BatteryManager.BATTERY_STATUS_DISCHARGING) return "Discharging";
            if (batteryStatus == BatteryManager.BATTERY_STATUS_NOT_CHARGING) return "Not charging";
            return "Status unavailable";
        }
        String tempStatus() {
            if (Float.isNaN(temperature)) return "Unavailable";
            if (health == BatteryManager.BATTERY_HEALTH_OVERHEAT || temperature >= 45) return "Hot";
            if (temperature < 0) return "Cold";
            if (temperature >= 40) return "Warm";
            return "Normal";
        }
        String healthLabel() {
            switch(health) {
                case BatteryManager.BATTERY_HEALTH_GOOD: return "Good";
                case BatteryManager.BATTERY_HEALTH_OVERHEAT: return "Overheating";
                case BatteryManager.BATTERY_HEALTH_COLD: return "Cold";
                case BatteryManager.BATTERY_HEALTH_DEAD: return "Dead";
                case BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE: return "Over-voltage";
                case BatteryManager.BATTERY_HEALTH_UNSPECIFIED_FAILURE: return "Failure reported";
                default: return "Unavailable";
            }
        }
        String timeLabel() {
            if (batteryStatus == BatteryManager.BATTERY_STATUS_FULL) return "Fully charged";
            if (!charging()) return "Not charging";
            if (remainingMs <= 0) return "Estimate unavailable";
            long min = Math.max(1, (remainingMs + 59999) / 60000);
            return min >= 60 ? String.format(Locale.US,"≈ %d h %02d min",min/60,min%60) : "≈ " + min + " min";
        }
        String report() {
            return "DevicePulse report\nModel: " + model + "\nAndroid: " + android + "\nBuild: " + build
                + "\nBattery: " + percentLabel(batteryPercent) + " • " + state()
                + "\nBattery temperature: " + temperatureLabel(temperature)
                + "\nBattery health: " + healthLabel()
                + "\nStorage: " + usageText(storageTotal,storageAvailable)
                + "\nMemory: " + usageText(ramTotal,ramAvailable);
        }
    }

    static Snapshot read(Context context) {
        Snapshot s = new Snapshot();
        Intent battery = context.registerReceiver(null,new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if (battery != null) {
            int level = battery.getIntExtra(BatteryManager.EXTRA_LEVEL,-1);
            int scale = battery.getIntExtra(BatteryManager.EXTRA_SCALE,-1);
            s.batteryPercent = scale > 0 && level >= 0 ? Math.min(100,Math.round(level*100f/scale)) : -1;
            s.batteryStatus = battery.getIntExtra(BatteryManager.EXTRA_STATUS,BatteryManager.BATTERY_STATUS_UNKNOWN);
            s.plug = battery.getIntExtra(BatteryManager.EXTRA_PLUGGED,0);
            s.health = battery.getIntExtra(BatteryManager.EXTRA_HEALTH,BatteryManager.BATTERY_HEALTH_UNKNOWN);
            if (battery.hasExtra(BatteryManager.EXTRA_TEMPERATURE)) {
                int t = battery.getIntExtra(BatteryManager.EXTRA_TEMPERATURE,Integer.MIN_VALUE);
                if (t != Integer.MIN_VALUE) s.temperature = t/10f;
            }
            s.voltage = battery.getIntExtra(BatteryManager.EXTRA_VOLTAGE,-1);
            String tech = battery.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY);
            s.technology = tech == null ? "" : tech;
        }
        if (s.charging()) {
            BatteryManager bm = (BatteryManager)context.getSystemService(Context.BATTERY_SERVICE);
            if (bm != null) {
                try { s.remainingMs = bm.computeChargeTimeRemaining(); }
                catch (RuntimeException ignored) { s.remainingMs = -1; }
            }
        }
        try {
            StatFs fs = new StatFs(Environment.getDataDirectory().getAbsolutePath());
            s.storageTotal = fs.getTotalBytes();
            s.storageAvailable = fs.getAvailableBytes();
        } catch (RuntimeException ignored) {}
        ActivityManager am = (ActivityManager)context.getSystemService(Context.ACTIVITY_SERVICE);
        if (am != null) {
            ActivityManager.MemoryInfo mem = new ActivityManager.MemoryInfo();
            am.getMemoryInfo(mem);
            s.ramTotal = mem.totalMem;
            s.ramAvailable = mem.availMem;
        }
        return s;
    }

    static String percentLabel(int v) { return v < 0 ? "—" : v + "%"; }
    static int usage(long total,long available) { return total <= 0 || available < 0 ? -1 : (int)Math.round(100.0*Math.max(0,Math.min(total,total-available))/total); }
    static String bytes(long value) {
        if (value < 0) return "—";
        double gb=value/1_000_000_000.0;
        return String.format(Locale.US, gb >= 10 ? "%.1f GB" : "%.1f GB",gb);
    }
    static String usageText(long total,long available) { return total <= 0 || available < 0 ? "Unavailable" : bytes(Math.max(0,total-available))+" / "+bytes(total); }
    static String temperatureLabel(float v) { return Float.isNaN(v) ? "—" : String.format(Locale.US, "%.0f °C", v); }
}
