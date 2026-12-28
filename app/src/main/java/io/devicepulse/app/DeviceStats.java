package io.devicepulse.app;

import android.app.ActivityManager;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Environment;
import android.os.StatFs;
import android.os.PowerManager;
import android.os.Debug;
import android.os.SystemClock;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.util.DisplayMetrics;
import android.view.WindowManager;
import android.hardware.Sensor;
import android.hardware.SensorManager;
import java.util.ArrayList;
import java.util.List;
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
        int currentMicroAmps = Integer.MIN_VALUE, chargeMicroAh = Integer.MIN_VALUE;
        boolean powerSave;
        long uptimeMs;
        int cores, displayWidth, displayHeight, dpi;
        float refreshHz;
        String brand = Build.MANUFACTURER, hardware = Build.HARDWARE, abi = Build.SUPPORTED_ABIS.length > 0 ? Build.SUPPORTED_ABIS[0] : "Unavailable";
        String network = "Unavailable", internetState="Unavailable";
        int downKbps=-1, upKbps=-1;
        long appPssKiB=-1;
        String securityPatch=Build.VERSION.SECURITY_PATCH, kernel=System.getProperty("os.version","Unavailable");
        boolean lowMemory;
        final List<String> sensors = new ArrayList<>();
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
        String powerLabel(){return currentMicroAmps==Integer.MIN_VALUE||voltage<=0?"Unavailable":String.format(Locale.US,"%+.2f W",instantPowerWatts(currentMicroAmps,voltage));}
        String currentLabel() {return currentMicroAmps==Integer.MIN_VALUE?"Unavailable":String.format(Locale.US,"%+.0f mA",currentMicroAmps/1000f);}
        String chargeLabel() {return chargeMicroAh==Integer.MIN_VALUE||chargeMicroAh<0?"Unavailable":String.format(Locale.US,"%.0f mAh",chargeMicroAh/1000f);}
        String uptimeLabel() {
            long minutes=uptimeMs/60000L, hours=minutes/60;
            return hours>=24?String.format(Locale.US,"%d d %d h",hours/24,hours%24):String.format(Locale.US,"%d h %02d min",hours,minutes%60);
        }
        String plugLabel() {
            if(plug==0)return "Unplugged";
            if((plug & BatteryManager.BATTERY_PLUGGED_AC)!=0)return "AC charger";
            if((plug & BatteryManager.BATTERY_PLUGGED_USB)!=0)return "USB";
            if((plug & BatteryManager.BATTERY_PLUGGED_WIRELESS)!=0)return "Wireless";
            return "External power";
        }
        String report() {
            return "DevicePulse report\nModel: " + model + "\nAndroid: " + android + "\nBuild: " + build
                + "\nBattery: " + percentLabel(batteryPercent) + " • " + state()
                + "\nBattery temperature: " + temperatureLabel(temperature)
                + "\nBattery health: " + healthLabel() + "\nVoltage: " + (voltage>0?voltage+" mV":"Unavailable") + "\nCurrent: " + currentLabel() + "\nBattery power estimate: " + powerLabel() + "\nPower source: " + plugLabel()
                + "\nStorage: " + usageText(storageTotal,storageAvailable)
                + "\nMemory: " + usageText(ramTotal,ramAvailable)
                + "\nProcessor: " + hardware + " • " + cores + " cores • " + abi
                + "\nDisplay: " + displayWidth + " × " + displayHeight + " • " + dpi + " dpi"
                + "\nNetwork: " + network + " • " + internetState + "\nUptime: " + uptimeLabel() + "\nSecurity patch: " + securityPatch + "\nKernel: " + kernel
                + "\nSensors: " + sensors.size();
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
        {
            BatteryManager bm = (BatteryManager)context.getSystemService(Context.BATTERY_SERVICE);
            if (bm != null) {
                try {
                    if(s.charging()) s.remainingMs=bm.computeChargeTimeRemaining();
                    s.currentMicroAmps=bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW);
                    s.chargeMicroAh=bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER);
                } catch (RuntimeException ignored) {}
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
            s.lowMemory=mem.lowMemory;
        }
        PowerManager pm=(PowerManager)context.getSystemService(Context.POWER_SERVICE);
        s.powerSave=pm!=null&&pm.isPowerSaveMode();
        s.uptimeMs=SystemClock.elapsedRealtime();
        s.appPssKiB=Debug.getPss();
        s.cores=Runtime.getRuntime().availableProcessors();
        WindowManager wm=(WindowManager)context.getSystemService(Context.WINDOW_SERVICE);
        if(wm!=null){
            DisplayMetrics dm=new DisplayMetrics();
            wm.getDefaultDisplay().getRealMetrics(dm);
            s.displayWidth=dm.widthPixels; s.displayHeight=dm.heightPixels; s.dpi=dm.densityDpi;
            s.refreshHz=wm.getDefaultDisplay().getRefreshRate();
        }
        ConnectivityManager cm=(ConnectivityManager)context.getSystemService(Context.CONNECTIVITY_SERVICE);
        if(cm!=null){
            Network n=cm.getActiveNetwork();
            if(n==null){s.network="Offline";s.internetState="No active network";}
            else {
                NetworkCapabilities nc=cm.getNetworkCapabilities(n);
                if(nc!=null){
                    s.internetState=nc.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)?"Validated by Android":"Not validated";
                    s.downKbps=nc.getLinkDownstreamBandwidthKbps();s.upKbps=nc.getLinkUpstreamBandwidthKbps();
                    if(nc.hasTransport(NetworkCapabilities.TRANSPORT_VPN))s.network="VPN";
                    else if(nc.hasTransport(NetworkCapabilities.TRANSPORT_WIFI))s.network="Wi-Fi";
                    else if(nc.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR))s.network="Mobile data";
                    else if(nc.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET))s.network="Ethernet";
                    else s.network="Connected";
                }
            }
        }
        SensorManager sm=(SensorManager)context.getSystemService(Context.SENSOR_SERVICE);
        if(sm!=null)for(Sensor sensor:sm.getSensorList(Sensor.TYPE_ALL))s.sensors.add(sensor.getName()+" • "+sensor.getVendor());
        return s;
    }

    static String percentLabel(int v) { return v < 0 ? "—" : v + "%"; }
    static int usage(long total,long available) { return total <= 0 || available < 0 ? -1 : (int)Math.round(100.0*Math.max(0,Math.min(total,total-available))/total); }
    static String bytes(long value) {
        if (value < 0) return "—";
        double gb=value/1_000_000_000.0;
        return String.format(Locale.US, "%.1f GB",gb);
    }
    static String usageText(long total,long available) { return total <= 0 || available < 0 ? "Unavailable" : bytes(Math.max(0,total-available))+" / "+bytes(total); }
    static double instantPowerWatts(int microAmps,int milliVolts){return microAmps/1_000_000.0*milliVolts/1000.0;}
    static String preciseTemperatureLabel(float v){return Float.isNaN(v)?"—":String.format(Locale.US,"%.1f °C",v);}
    static String bandwidthLabel(int kbps){return kbps<=0?"Unavailable":String.format(Locale.US,"%.1f Mbps",kbps/1000.0);}
    static String temperatureLabel(float v) { return Float.isNaN(v) ? "—" : String.format(Locale.US, "%.0f °C", v); }
}
