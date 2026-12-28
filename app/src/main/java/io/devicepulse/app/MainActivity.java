package io.devicepulse.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.drawable.ColorDrawable;
import android.view.Window;
import java.util.List;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.SystemClock;
import java.util.Locale;
import android.widget.Space;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

public final class MainActivity extends Activity implements SensorEventListener {
    private static final int BG = Color.rgb(231,239,252);
    private static final int CARD = Color.rgb(246,250,255);
    private static final int LINE = Color.rgb(217,229,246);
    private static final int BLUE = Color.rgb(5,111,250);
    private static final int BLUE_TEXT = Color.rgb(0,63,193);
    private static final int INK = Color.rgb(14,24,40);
    private static final int MUTED = Color.rgb(68,79,98);
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable ticker = new Runnable() {
        @Override public void run() { refresh(false); handler.postDelayed(this,5000); }
    };

    private DeviceStats.Snapshot stats;
    private BatteryRing ring;
    private UsageBar storageBar;
    private TextView batteryState, batteryTimeCaption, batteryTime, storageValue, storageUsed,
            temperatureValue, temperatureStatus, ramValue, ramUsed, modelValue, androidValue, buildValue, refreshStatus;
    private LinearLayout overviewPage, hardwarePage, sensorsPage, historyPage;
    private ScrollView scroll;
    private final TextView[] tabs=new TextView[4];
    private int selectedTab=0;
    private boolean foreground=false;
    private TextView batteryHealth, batteryVoltage, batteryCurrent, batterySource, batteryCharge;
    private TextView diskFree, diskTotal, ramFree, ramTotal, hardwareName, cpuCores, abiValue, displayRes, displayDpi, displayHz, netValue, uptimeValue, powerValue, vendorValue, sensorCount, accelValue, gyroValue;
    private LinearLayout sensorList;
    private SensorManager sensorManager;
    private Sensor accel, gyro, light, proximity, magnet;
    private TextView lightValue, proximityValue, magnetValue, batteryWatt, preciseTemp, systemPatch, kernelValue, memoryPressure, ownMemory, networkValidation, bandwidthDown, bandwidthUp, healthSummary, historySummary;
    private final HistoryBuffer history=new HistoryBuffer();
    private HistoryChart chargeChart,tempChart,ramChart,storageChart;
    private SharedPreferences historyPrefs;
    private long lastSave=0, lastExtraSensor=0;
    private long lastAccelUpdate=0, lastGyroUpdate=0;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().getDecorView().setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        getWindow().getDecorView().setTextDirection(View.TEXT_DIRECTION_LTR);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        sensorManager=(SensorManager)getSystemService(Context.SENSOR_SERVICE);
        if(sensorManager!=null) {
            accel=sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
            gyro=sensorManager.getDefaultSensor(Sensor.TYPE_GYROSCOPE);
            light=sensorManager.getDefaultSensor(Sensor.TYPE_LIGHT);
            proximity=sensorManager.getDefaultSensor(Sensor.TYPE_PROXIMITY);
            magnet=sensorManager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD);
        }
        historyPrefs=getSharedPreferences("devicepulse_history",MODE_PRIVATE);
        history.restore(historyPrefs.getString("samples",""),System.currentTimeMillis());
        buildUi();
        refresh(false);
    }

    private int dp(float v) { return Math.round(v*getResources().getDisplayMetrics().density); }
    private LinearLayout col() {
        LinearLayout l=new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); l.setLayoutDirection(View.LAYOUT_DIRECTION_LTR); return l;
    }
    private LinearLayout row() {
        LinearLayout l=new LinearLayout(this); l.setOrientation(LinearLayout.HORIZONTAL); l.setGravity(Gravity.CENTER_VERTICAL); l.setLayoutDirection(View.LAYOUT_DIRECTION_LTR); return l;
    }
    private TextView text(String value, float size, int color, boolean bold) {
        TextView t=new TextView(this);
        t.setText(value); t.setTextSize(size); t.setTextColor(color);
        t.setTextDirection(View.TEXT_DIRECTION_LTR); t.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        t.setBreakStrategy(android.text.Layout.BREAK_STRATEGY_SIMPLE);
        t.setFontFeatureSettings("tnum"); t.setIncludeFontPadding(false);
        t.setTypeface(Typeface.create("sans-serif",bold?Typeface.BOLD:Typeface.NORMAL));
        return t;
    }
    private void pad(View v,int x,int y) { v.setPadding(dp(x),dp(y),dp(x),dp(y)); }
    private GradientDrawable rounded(int fill,float radius,int border) {
        GradientDrawable d=new GradientDrawable(); d.setColor(fill); d.setCornerRadius(dp(radius)); if(border!=0)d.setStroke(dp(1),border); return d;
    }
    private RippleDrawable pressed(int fill,float radius) {
        return new RippleDrawable(ColorStateList.valueOf(0x20076FFA),rounded(fill,radius,0),rounded(Color.WHITE,radius,0));
    }
    private void gap(LinearLayout l,int height) { View v=new View(this); l.addView(v,new LinearLayout.LayoutParams(1,dp(height))); }
    private LinearLayout card(LinearLayout parent) {
        LinearLayout c=col(); c.setBackground(rounded(CARD,17,LINE)); c.setElevation(dp(1.5f));
        pad(c,16,14);
        parent.addView(c,new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.WRAP_CONTENT));
        return c;
    }
    private void sectionTitle(LinearLayout into, String title, String icon, TextView trailing) {
        LinearLayout r=row();
        IconView i = new IconView(this,icon,INK); r.addView(i,new LinearLayout.LayoutParams(dp(23),dp(23)));
        TextView t=text(title,15,INK,true);
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,1);p.leftMargin=dp(8);r.addView(t,p);
        if(trailing!=null) r.addView(trailing,new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,ViewGroup.LayoutParams.WRAP_CONTENT));
        into.addView(r,new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private void buildUi() {
        LinearLayout root=col(); root.setBackgroundColor(BG);
        LinearLayout top=row(); top.setPadding(dp(18),0,dp(8),0);
        IconView logo=new IconView(this,"pulse",BLUE_TEXT);
        top.addView(logo,new LinearLayout.LayoutParams(dp(32),dp(32)));
        TextView title=text("DevicePulse",21,INK,true);
        LinearLayout.LayoutParams titleP=new LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,1);titleP.leftMargin=dp(12);top.addView(title,titleP);
        IconView menu=new IconView(this,"menu",INK);menu.setBackground(pressed(BG,22));menu.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);menu.setContentDescription("More options");menu.setOnClickListener(v->showMenu(menu));menu.setFocusable(true);
        top.addView(menu,new LinearLayout.LayoutParams(dp(48),dp(48)));
        root.addView(top,new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,dp(62)));

        LinearLayout tabStrip=row(); tabStrip.setPadding(dp(14),0,dp(14),dp(8));
        String[] names={"Home","Hardware","Sensors","History"};
        for(int i=0;i<names.length;i++){
            final int index=i;
            TextView t=text(names[i],12,INK,true);t.setGravity(Gravity.CENTER);t.setFocusable(true);
            t.setOnClickListener(v->selectTab(index));tabs[i]=t;
            LinearLayout.LayoutParams tp=new LinearLayout.LayoutParams(0,dp(44),1);
            if(i>0)tp.leftMargin=dp(6);
            tabStrip.addView(t,tp);
        }
        root.addView(tabStrip,new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.WRAP_CONTENT));

        scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setClipToPadding(false);scroll.setVerticalScrollBarEnabled(false);
        LinearLayout contentShell=col();contentShell.setPadding(dp(14),dp(4),dp(14),dp(22));contentShell.setClipToPadding(false);
        overviewPage=col();hardwarePage=col();sensorsPage=col();historyPage=col();
        contentShell.addView(overviewPage,new LinearLayout.LayoutParams(-1,-2));contentShell.addView(hardwarePage,new LinearLayout.LayoutParams(-1,-2));contentShell.addView(sensorsPage,new LinearLayout.LayoutParams(-1,-2));contentShell.addView(historyPage,new LinearLayout.LayoutParams(-1,-2));
        scroll.addView(contentShell,new ScrollView.LayoutParams(-1,-2));
        root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout content=overviewPage;

        // Battery hero: native Canvas ring, live percent, platform charging status and estimate.
        LinearLayout battery=card(content); battery.setPadding(dp(10),dp(15),dp(13),dp(15));
        LinearLayout hero=row();
        ring=new BatteryRing(this);
        // Keep enough room for the text on small (320dp) phones.
        int sw=getResources().getConfiguration().screenWidthDp;
        int ringSize=Math.max(100,Math.min(145,(int)(sw*0.40)));
        hero.addView(ring,new LinearLayout.LayoutParams(dp(ringSize),dp(ringSize)));
        LinearLayout detail=col(); detail.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams detailP=new LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,1); detailP.leftMargin=dp(13);
        hero.addView(detail,detailP);
        detail.addView(text("Battery",20,INK,true));
        gap(detail,8);
        batteryState=text("—",15,INK,false);detail.addView(batteryState);
        gap(detail,15);
        batteryTimeCaption=text("Estimated time to full",12,MUTED,false); detail.addView(batteryTimeCaption);
        gap(detail,5);
        batteryTime=text("—",14,INK,true); detail.addView(batteryTime);
        battery.addView(hero,new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.WRAP_CONTENT));

        gap(content,11);
        LinearLayout storage=card(content);
        storageValue=text("—",13,INK,false);
        sectionTitle(storage,"Storage","storage",null);
        gap(storage,7);
        storage.addView(storageValue,new LinearLayout.LayoutParams(-1,-2));
        gap(storage,4);storage.addView(text("Usable internal data partition",11,MUTED,false));
        gap(storage,12);
        storageBar=new UsageBar(this);
        storage.addView(storageBar,new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,dp(15)));
        gap(storage,8);
        storageUsed=text("—",13,INK,false); storage.addView(storageUsed);

        gap(content,11);
        LinearLayout pair=row();
        pair.setGravity(Gravity.TOP);
        LinearLayout temp=col(); temp.setBackground(rounded(CARD,17,LINE));temp.setElevation(dp(1.5f));pad(temp,13,13);
        temp.setMinimumHeight(dp(112));
        LinearLayout.LayoutParams half=new LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.MATCH_PARENT,1);
        half.rightMargin=dp(5); pair.addView(temp,half);
        compactTitle(temp,"Temp.","temperature"); gap(temp,11);
        temperatureValue=text("—",21,BLUE_TEXT,true);temperatureValue.setGravity(Gravity.CENTER);
        temp.addView(temperatureValue,new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.WRAP_CONTENT));
        gap(temp,7);temperatureStatus=text("—",13,INK,false);temperatureStatus.setGravity(Gravity.CENTER);temp.addView(temperatureStatus,new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout memory=col();memory.setBackground(rounded(CARD,17,LINE));memory.setElevation(dp(1.5f));pad(memory,13,13);
        memory.setMinimumHeight(dp(112));
        LinearLayout.LayoutParams half2=new LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.MATCH_PARENT,1);half2.leftMargin=dp(5);pair.addView(memory,half2);
        compactTitle(memory,"RAM","memory");gap(memory,11);
        ramValue=text("—",21,BLUE_TEXT,true);ramValue.setGravity(Gravity.CENTER);
        memory.addView(ramValue,new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.WRAP_CONTENT));
        gap(memory,7);ramUsed=text("—",13,INK,false);ramUsed.setGravity(Gravity.CENTER);memory.addView(ramUsed,new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.WRAP_CONTENT));
        content.addView(pair,new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.WRAP_CONTENT));

        gap(content,11);
        LinearLayout info=card(content);sectionTitle(info,"Device info","phone",null);
        gap(info,9);
        modelValue=infoRow(info,"Model",true);
        androidValue=infoRow(info,"Android",true);
        buildValue=infoRow(info,"Build number",false);

        gap(content,15);
        Button refresh=new Button(this);
        refresh.setAllCaps(false); refresh.setText("⟳  Refresh");refresh.setTextColor(BLUE_TEXT);refresh.setTextSize(16);refresh.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        refresh.setLetterSpacing(0);refresh.setElevation(0);refresh.setStateListAnimator(null);
        refresh.setBackground(pressed(Color.rgb(191,215,253),26));refresh.setContentDescription("Refresh device statistics");
        refresh.setOnClickListener(v->refresh(true));
        LinearLayout.LayoutParams refreshP=new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,dp(50));refreshP.leftMargin=dp(12);refreshP.rightMargin=dp(12);
        content.addView(refresh,refreshP);
        refreshStatus=text("Live • refreshes every 5 seconds",12,MUTED,false);
        refreshStatus.setGravity(Gravity.CENTER);gap(content,8);content.addView(refreshStatus,new LinearLayout.LayoutParams(-1,-2));
        gap(content,12);
        LinearLayout check=detailCard(content,"Quick check","pulse");
        healthSummary=text("Reading device status…",14,INK,false);check.addView(healthSummary);
        gap(check,8);check.addView(text("Based on battery temperature, free storage and Android memory pressure; not a battery capacity or health percentage.",11,MUTED,false));
        check.setOnClickListener(v->selectTab(1));check.setFocusable(true);
        battery.setOnClickListener(v->selectTab(1));battery.setFocusable(true);
        storage.setOnClickListener(v->selectTab(1));storage.setFocusable(true);

        buildHardware(hardwarePage);
        buildSensors(sensorsPage);
        buildHistory(historyPage);
        selectTab(0);
        setContentView(root);
    }

    private TextView infoRow(LinearLayout parent,String name,boolean divider) {
        LinearLayout r=row();r.setGravity(Gravity.TOP);r.setPadding(0,dp(7),0,dp(7));
        TextView label=text(name,14,INK,false);
        r.addView(label,new LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,0.40f));
        TextView value=text("—",13,INK,false);value.setGravity(Gravity.END | Gravity.TOP);
        value.setTextDirection(View.TEXT_DIRECTION_LTR);
        LinearLayout.LayoutParams vp=new LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,0.60f); vp.leftMargin=dp(12);
        r.addView(value,vp);
        parent.addView(r,new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.WRAP_CONTENT));
        if(divider) { View d=new View(this);d.setBackgroundColor(LINE);parent.addView(d,new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,dp(1))); }
        return value;
    }

    private void refresh(boolean user) {
        stats=DeviceStats.read(this);
        ring.setLevel(stats.batteryPercent);
        batteryState.setText(DeviceStats.percentLabel(stats.batteryPercent)+" • "+stats.state()+(stats.charging()?" ⚡":""));
        batteryTimeCaption.setText(stats.charging()?"Estimated time to full":"Charging status");
        batteryTime.setText(stats.timeLabel());
        storageValue.setText(DeviceStats.usageText(stats.storageTotal,stats.storageAvailable));
        int st=DeviceStats.usage(stats.storageTotal,stats.storageAvailable);storageBar.setLevel(st);
        storageUsed.setText(st>=0?st+"% used":"Unavailable");
        temperatureValue.setText(DeviceStats.preciseTemperatureLabel(stats.temperature));
        temperatureStatus.setText(stats.tempStatus());
        if (stats.tempStatus().equals("Hot")) temperatureValue.setTextColor(Color.rgb(178,58,18)); else temperatureValue.setTextColor(BLUE_TEXT);
        ramValue.setText(stats.ramTotal>0 && stats.ramAvailable>=0?DeviceStats.bytes(Math.max(0,stats.ramTotal-stats.ramAvailable)):"—");
        int r=DeviceStats.usage(stats.ramTotal,stats.ramAvailable);ramUsed.setText(r>=0?r+"% of "+DeviceStats.bytes(stats.ramTotal):"Unavailable");
        modelValue.setText(stats.model);androidValue.setText(stats.android);buildValue.setText(stats.build);
        if (user) refreshStatus.setText("Updated just now • live monitoring");
        if(healthSummary!=null){
            int usage=DeviceStats.usage(stats.storageTotal,stats.storageAvailable);
            String disk=usage<0?"Storage unavailable":usage>=90?"Storage nearly full":usage>=80?"Low storage space":"Storage available";
            String mem=stats.ramTotal<=0?"Memory unavailable":stats.lowMemory?"Memory pressure reported":"No low-memory warning";
            healthSummary.setText(disk+"\n"+mem+"\nBattery temperature: "+stats.tempStatus());
        }
        if(foreground){
            long now=System.currentTimeMillis();
            history.add(new HistoryBuffer.Sample(now,stats.batteryPercent,stats.temperature,DeviceStats.usage(stats.ramTotal,stats.ramAvailable),DeviceStats.usage(stats.storageTotal,stats.storageAvailable)));
            if(now-lastSave>=30000){saveHistory();lastSave=now;}
        }
        refreshCharts();
        updateHardware();
        if(sensorCount!=null)sensorCount.setText(stats.sensors.size()+" detected");
        if(sensorList!=null&&sensorList.getChildCount()==0) {
            for(String name:stats.sensors){
                TextView item=text(name,13,INK,false);item.setPadding(0,dp(9),0,dp(9));sensorList.addView(item,new LinearLayout.LayoutParams(-1,-2));
            }
            if(stats.sensors.isEmpty())sensorList.addView(text("No sensors reported by Android.",13,MUTED,false));
        }
    }

    private void showMenu(View anchor) {
        Dialog dialog=new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout sheet=col();sheet.setPadding(dp(20),dp(15),dp(20),dp(22));sheet.setBackground(rounded(CARD,26,LINE));
        TextView heading=text("DevicePulse",20,INK,true);sheet.addView(heading);gap(sheet,10);
        String[] actions={"Refresh now","Battery details","Copy device report","Share device report","About DevicePulse"};
        for(String action:actions){
            TextView option=text(action,16,INK,false);option.setPadding(dp(12),0,dp(12),0);option.setGravity(Gravity.CENTER_VERTICAL|Gravity.START);
            option.setBackground(pressed(CARD,13));option.setFocusable(true);option.setOnClickListener(v->{dialog.dismiss();menuAction(action);});
            sheet.addView(option,new LinearLayout.LayoutParams(-1,dp(52)));
        }
        dialog.setContentView(sheet);
        Window win=dialog.getWindow();
        if(win!=null){win.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));win.setLayout(-1,-2);win.setGravity(Gravity.BOTTOM);win.addFlags(android.view.WindowManager.LayoutParams.FLAG_DIM_BEHIND);win.setDimAmount(.30f);}
        dialog.show();
        if(win!=null)win.setLayout(-1,-2);
    }
    private void menuAction(String name){
        if(name.equals("Refresh now"))refresh(true);
        else if(name.equals("Battery details"))selectTab(1);
        else if(name.equals("Copy device report")){
            refresh(false);ClipboardManager c=(ClipboardManager)getSystemService(Context.CLIPBOARD_SERVICE);
            if(c!=null){c.setPrimaryClip(ClipData.newPlainText("DevicePulse",stats.report()));Toast.makeText(this,"Report copied",Toast.LENGTH_SHORT).show();}
        }else if(name.equals("Share device report")){
            refresh(false);shareText("DevicePulse report",stats.report());
        }else{
            new AlertDialog.Builder(this).setTitle("DevicePulse • 1.2")
             .setMessage("Native Android diagnostics. Measurements are local and no Internet permission is requested.\n\nHistory keeps up to 30 minutes of foreground observations on this device. Unavailable hardware readings are not estimated.")
             .setPositiveButton("OK",null).show();
        }
    }
    private void shareText(String title,String value){
        Intent i=new Intent(Intent.ACTION_SEND);i.setType("text/plain");i.putExtra(Intent.EXTRA_SUBJECT,title);i.putExtra(Intent.EXTRA_TEXT,value);
        startActivity(Intent.createChooser(i,title));
    }
    @Override protected void onResume(){super.onResume();foreground=true;handler.removeCallbacks(ticker);handler.post(ticker);updateSensorRegistration();}
    @Override protected void onPause(){foreground=false;handler.removeCallbacks(ticker);updateSensorRegistration();saveHistory();super.onPause();}
    @Override public void onBackPressed(){if(selectedTab!=0){selectTab(0);}else super.onBackPressed();}

    private void compactTitle(LinearLayout into,String label,String icon) {
        LinearLayout r=row();IconView i=new IconView(this,icon,INK);
        r.addView(i,new LinearLayout.LayoutParams(dp(22),dp(22)));
        TextView t=text(label,14,INK,true);LinearLayout.LayoutParams tp=new LinearLayout.LayoutParams(0,-2,1);tp.leftMargin=dp(7);r.addView(t,tp);
        into.addView(r,new LinearLayout.LayoutParams(-1,-2));
    }

    private void selectTab(int index) {
        selectedTab=index;
        overviewPage.setVisibility(index==0?View.VISIBLE:View.GONE);
        hardwarePage.setVisibility(index==1?View.VISIBLE:View.GONE);
        sensorsPage.setVisibility(index==2?View.VISIBLE:View.GONE);
        historyPage.setVisibility(index==3?View.VISIBLE:View.GONE);
        for(int i=0;i<tabs.length;i++){
            tabs[i].setBackground(pressed(i==index?BLUE:0xFFF3F7FD,15));
            tabs[i].setTextColor(i==index?Color.WHITE:INK);
            tabs[i].setSelected(i==index);
        }
        if(scroll!=null)scroll.post(()->scroll.scrollTo(0,0));
        updateSensorRegistration();
    }

    private LinearLayout detailCard(LinearLayout page,String title,String icon){
        LinearLayout c=card(page);sectionTitle(c,title,icon,null);gap(c,10);return c;
    }
    private void buildHardware(LinearLayout page){
        LinearLayout battery=detailCard(page,"Battery diagnostics","battery");
        batteryHealth=infoRow(battery,"Health",true);batteryVoltage=infoRow(battery,"Voltage",true);
        batteryCurrent=infoRow(battery,"Current",true);batteryWatt=infoRow(battery,"Battery power est.",true);preciseTemp=infoRow(battery,"Temperature",true);batterySource=infoRow(battery,"Power source",true);batteryCharge=infoRow(battery,"Charge counter",false);
        gap(battery,5);battery.addView(text("Current is reported by Android; power is calculated from battery voltage and current. Charge counter is remaining charge, not design capacity.",11,MUTED,false));
        gap(page,10);
        LinearLayout capacity=detailCard(page,"Storage & memory","storage");
        diskFree=infoRow(capacity,"Storage free",true);diskTotal=infoRow(capacity,"Storage total",true);
        ramFree=infoRow(capacity,"RAM free",true);ramTotal=infoRow(capacity,"RAM total",true);
        memoryPressure=infoRow(capacity,"Memory pressure",true);ownMemory=infoRow(capacity,"App memory (PSS)",false);
        gap(page,10);
        LinearLayout cpu=detailCard(page,"Processor","memory");
        hardwareName=infoRow(cpu,"Hardware",true);cpuCores=infoRow(cpu,"Available cores",true);abiValue=infoRow(cpu,"Architecture",false);
        gap(page,10);
        LinearLayout display=detailCard(page,"Display","phone");
        displayRes=infoRow(display,"Resolution",true);displayDpi=infoRow(display,"Density",true);displayHz=infoRow(display,"Refresh rate",false);
        gap(page,10);
        LinearLayout system=detailCard(page,"System & network","network");
        vendorValue=infoRow(system,"Manufacturer",true);systemPatch=infoRow(system,"Security patch",true);kernelValue=infoRow(system,"Kernel",true);
        netValue=infoRow(system,"Connection",true);networkValidation=infoRow(system,"Internet status",true);
        bandwidthDown=infoRow(system,"Reported downlink",true);bandwidthUp=infoRow(system,"Reported uplink",true);
        uptimeValue=infoRow(system,"Uptime",true);powerValue=infoRow(system,"Power saver",false);
        gap(system,5);system.addView(text("Network estimates are reported by Android; no online speed test is performed.",11,MUTED,false));
    }
    private void updateHardware(){
        if(batteryHealth==null)return;
        batteryHealth.setText(stats.healthLabel());batteryVoltage.setText(stats.voltage>0?stats.voltage+" mV":"Unavailable");
        batteryCurrent.setText(stats.currentLabel());batteryWatt.setText(stats.powerLabel());preciseTemp.setText(DeviceStats.preciseTemperatureLabel(stats.temperature));batterySource.setText(stats.plugLabel());batteryCharge.setText(stats.chargeLabel());
        diskFree.setText(DeviceStats.bytes(stats.storageAvailable));diskTotal.setText(DeviceStats.bytes(stats.storageTotal));
        ramFree.setText(DeviceStats.bytes(stats.ramAvailable));ramTotal.setText(DeviceStats.bytes(stats.ramTotal));
        memoryPressure.setText(stats.ramTotal<=0?"Unavailable":stats.lowMemory?"Low memory":"Normal");
        ownMemory.setText(stats.appPssKiB>=0?String.format(Locale.US,"%.1f MiB",stats.appPssKiB/1024.0):"Unavailable");
        hardwareName.setText(stats.hardware);cpuCores.setText(Integer.toString(stats.cores));abiValue.setText(stats.abi);
        displayRes.setText(stats.displayWidth>0?stats.displayWidth+" × "+stats.displayHeight:"Unavailable");
        displayDpi.setText(stats.dpi>0?stats.dpi+" dpi":"Unavailable");
        displayHz.setText(stats.refreshHz>0?String.format(Locale.US,"%.0f Hz",stats.refreshHz):"Unavailable");
        vendorValue.setText(stats.brand);systemPatch.setText(stats.securityPatch.isEmpty()?"Unavailable":stats.securityPatch);kernelValue.setText(stats.kernel);
        netValue.setText(stats.network);networkValidation.setText(stats.internetState);bandwidthDown.setText(DeviceStats.bandwidthLabel(stats.downKbps));bandwidthUp.setText(DeviceStats.bandwidthLabel(stats.upKbps));
        uptimeValue.setText(stats.uptimeLabel());powerValue.setText(stats.powerSave?"On":"Off");
    }

    private void buildSensors(LinearLayout page){
        LinearLayout live=detailCard(page,"Live motion","motion");
        live.addView(text("Accelerometer  •  m/s²",14,INK,true));gap(live,8);
        accelValue=text(accel==null?"Not available":"Waiting for sensor…",17,BLUE_TEXT,true);
        live.addView(accelValue);gap(live,16);
        live.addView(text("Gyroscope  •  rad/s",14,INK,true));gap(live,8);
        gyroValue=text(gyro==null?"Not available":"Waiting for sensor…",17,BLUE_TEXT,true);
        live.addView(gyroValue);gap(live,16);
        live.addView(text("Ambient light • lux",14,INK,true));gap(live,5);
        lightValue=text(light==null?"Not available":"Waiting for sensor…",17,BLUE_TEXT,true);live.addView(lightValue);gap(live,16);
        live.addView(text("Proximity • cm",14,INK,true));gap(live,5);
        proximityValue=text(proximity==null?"Not available":"Waiting for sensor…",17,BLUE_TEXT,true);live.addView(proximityValue);gap(live,16);
        live.addView(text("Magnetic field • µT",14,INK,true));gap(live,5);
        magnetValue=text(magnet==null?"Not available":"Waiting for sensor…",17,BLUE_TEXT,true);live.addView(magnetValue);gap(live,12);
        live.addView(text("Move your phone gently to see live X, Y and Z readings.",12,MUTED,false));
        gap(page,10);
        LinearLayout all=detailCard(page,"Available sensors","memory");
        sensorCount=text("—",16,BLUE_TEXT,true);all.addView(sensorCount);gap(all,10);
        sensorList=col();all.addView(sensorList,new LinearLayout.LayoutParams(-1,-2));
    }
    private void updateSensorRegistration(){
        if(sensorManager==null)return;
        sensorManager.unregisterListener(this);
        if(foreground && selectedTab==2){
            if(accel!=null)sensorManager.registerListener(this,accel,SensorManager.SENSOR_DELAY_UI);
            if(gyro!=null)sensorManager.registerListener(this,gyro,SensorManager.SENSOR_DELAY_UI);
            if(light!=null)sensorManager.registerListener(this,light,SensorManager.SENSOR_DELAY_UI);
            if(proximity!=null)sensorManager.registerListener(this,proximity,SensorManager.SENSOR_DELAY_UI);
            if(magnet!=null)sensorManager.registerListener(this,magnet,SensorManager.SENSOR_DELAY_UI);
        }
    }
    @Override public void onSensorChanged(SensorEvent event){
        if(!foreground||selectedTab!=2||event.values.length<1)return;
        long now=SystemClock.elapsedRealtime();
        int type=event.sensor.getType();
        if(type==Sensor.TYPE_LIGHT){lightValue.setText(String.format(Locale.US,"%.1f lux",event.values[0]));return;}
        if(type==Sensor.TYPE_PROXIMITY){proximityValue.setText(String.format(Locale.US,"%.1f cm",event.values[0]));return;}
        if(event.values.length<3)return;
        if(type==Sensor.TYPE_MAGNETIC_FIELD){
            if(now-lastExtraSensor>=200){double m=Math.sqrt(event.values[0]*event.values[0]+event.values[1]*event.values[1]+event.values[2]*event.values[2]);magnetValue.setText(String.format(Locale.US,"%.1f µT",m));lastExtraSensor=now;}
            return;
        }
        String value=String.format(Locale.US,"X  %.2f\nY  %.2f\nZ  %.2f",event.values[0],event.values[1],event.values[2]);
        if(event.sensor.getType()==Sensor.TYPE_ACCELEROMETER&&now-lastAccelUpdate>=200){accelValue.setText(value);lastAccelUpdate=now;}
        if(event.sensor.getType()==Sensor.TYPE_GYROSCOPE&&now-lastGyroUpdate>=200){gyroValue.setText(value);lastGyroUpdate=now;}
    }
    @Override public void onAccuracyChanged(Sensor sensor,int accuracy){}

    private void buildHistory(LinearLayout page){
        LinearLayout info=detailCard(page,"Foreground history","pulse");
        historySummary=text("Collecting readings…",14,INK,true);info.addView(historySummary);gap(info,6);
        info.addView(text("Last 30 minutes, sampled every 5 seconds only while DevicePulse is open. Gaps are not interpolated.",12,MUTED,false));
        gap(page,10);
        chargeChart=addChart(page,"Battery charge (%)",0,BLUE,0,100);
        gap(page,10);tempChart=addChart(page,"Battery temperature (°C)",1,0xFFE77939,0,60);
        gap(page,10);ramChart=addChart(page,"RAM used (%)",2,0xFF6950D2,0,100);
        gap(page,10);storageChart=addChart(page,"Storage used (%)",3,0xFF008D85,0,100);
        gap(page,14);
        Button share=new Button(this);share.setAllCaps(false);share.setText("Share history CSV");share.setTextColor(BLUE_TEXT);share.setBackground(pressed(0xFFDAE9FF,15));
        share.setOnClickListener(v->shareText("DevicePulse history",history.csv(System.currentTimeMillis())));page.addView(share,new LinearLayout.LayoutParams(-1,dp(48)));
        gap(page,8);
        Button clear=new Button(this);clear.setAllCaps(false);clear.setText("Clear history");clear.setTextColor(MUTED);clear.setBackground(pressed(CARD,15));
        clear.setOnClickListener(v->new AlertDialog.Builder(this).setTitle("Clear local history?").setMessage("Only the stored diagnostic readings will be removed.").setNegativeButton("Cancel",null).setPositiveButton("Clear",(d,w)->{history.clear();saveHistory();refreshCharts();}).show());
        page.addView(clear,new LinearLayout.LayoutParams(-1,dp(48)));
    }
    private HistoryChart addChart(LinearLayout page,String title,int metric,int color,float min,float max){
        LinearLayout chart=detailCard(page,title,"pulse");HistoryChart graph=new HistoryChart(this,title,metric,color,min,max);
        chart.addView(graph,new LinearLayout.LayoutParams(-1,dp(145)));return graph;
    }
    private void saveHistory(){
        if(historyPrefs!=null)historyPrefs.edit().putString("samples",history.serialize()).apply();
    }
    private void refreshCharts(){
        if(historySummary==null)return;
        List<HistoryBuffer.Sample> data=history.view(System.currentTimeMillis());
        historySummary.setText(data.size()+" actual samples");
        if(chargeChart!=null){chargeChart.setData(data);tempChart.setData(data);ramChart.setData(data);storageChart.setData(data);}
    }
    private final class HistoryChart extends View{
        private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int metric,color;private final float lower,upper;private final String label;
        private List<HistoryBuffer.Sample> data=new java.util.ArrayList<>();
        HistoryChart(Context context,String label,int metric,int color,float lower,float upper){super(context);this.label=label;this.metric=metric;this.color=color;this.lower=lower;this.upper=upper;setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);}
        private float value(HistoryBuffer.Sample sample){
            float v=metric==0?sample.battery:metric==1?sample.temp:metric==2?sample.ram:sample.storage;
            return (metric!=1&&v<0)||!Float.isFinite(v)?Float.NaN:v;
        }
        void setData(List<HistoryBuffer.Sample> values){data=values;int valid=0;float last=Float.NaN;for(HistoryBuffer.Sample s:data){float v=value(s);if(Float.isFinite(v)){valid++;last=v;}}
            setContentDescription(label+": "+valid+" measurements"+(valid>0?", latest "+last:""));invalidate();}
        @Override protected void onDraw(Canvas c){
            super.onDraw(c);float left=dp(34),right=getWidth()-dp(6),top=dp(12),bottom=getHeight()-dp(25);
            if(right<=left||bottom<=top)return;
            long now=System.currentTimeMillis();
            long span=data.isEmpty()?60000L:Math.max(60000L,Math.min(HistoryBuffer.WINDOW_MS,now-data.get(0).time+15000L));
            long oldest=now-span;
            float lo=lower,hi=upper;
            if(metric==1)for(HistoryBuffer.Sample sample:data){float v=value(sample);if(Float.isFinite(v)){lo=Math.min(lo,(float)Math.floor(v/10f)*10);hi=Math.max(hi,(float)Math.ceil(v/10f)*10);}}
            p.setTextSize(dp(10));p.setTypeface(Typeface.create("sans-serif",Typeface.NORMAL));p.setStrokeWidth(dp(1));p.setStyle(Paint.Style.FILL);
            for(int i=0;i<=4;i++){float y=top+(bottom-top)*i/4f;p.setColor(LINE);c.drawLine(left,y,right,y,p);p.setColor(MUTED);p.setTextAlign(Paint.Align.RIGHT);c.drawText(String.format(Locale.US,"%.0f",hi-(hi-lo)*i/4f),left-dp(5),y+dp(3),p);}
            p.setColor(MUTED);p.setTextAlign(Paint.Align.LEFT);c.drawText(Math.max(1,(span+59999L)/60000L)+"m ago",left,bottom+dp(17),p);p.setTextAlign(Paint.Align.RIGHT);c.drawText("Now",right,bottom+dp(17),p);
            float px=0,py=0;long prev=-1;int valid=0;
            c.save();c.clipRect(left,top,right,bottom);
            p.setStrokeWidth(dp(2.5f));p.setColor(color);p.setStrokeCap(Paint.Cap.ROUND);
            for(HistoryBuffer.Sample s:data){
               float v=value(s);if(!Float.isFinite(v)||s.time<oldest||s.time>now){prev=-1;continue;}
               float x=left+(right-left)*(s.time-oldest)/span;
               float y=bottom-(bottom-top)*(v-lo)/(hi-lo);
               y=Math.max(top,Math.min(bottom,y));
               if(prev>=0&&s.time-prev<=15000)c.drawLine(px,py,x,y,p);
               c.drawCircle(x,y,dp(2),p);prev=s.time;px=x;py=y;valid++;
            }
            c.restore();
            if(valid==0){p.setColor(MUTED);p.setTextAlign(Paint.Align.CENTER);c.drawText("No valid readings yet",(left+right)/2,(top+bottom)/2,p);}
        }
    }
    private final class BatteryRing extends View {
        private int level=-1;private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        BatteryRing(Context c){super(c);setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);}
        void setLevel(int l){level=l;setContentDescription("Battery "+DeviceStats.percentLabel(l));invalidate();}
        @Override protected void onDraw(Canvas c) {
            super.onDraw(c);float size=Math.min(getWidth(),getHeight()),cx=getWidth()/2f,cy=getHeight()/2f;
            float w=size*0.112f,r=size/2-w/2-dp(2);RectF b=new RectF(cx-r,cy-r,cx+r,cy+r);
            p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(w);p.setStrokeCap(Paint.Cap.ROUND);p.setColor(Color.rgb(191,215,251));c.drawCircle(cx,cy,r,p);
            if(level>0){p.setColor(BLUE);c.drawArc(b,-90,level*3.6f,false,p);}
            // Native vector battery glyph inside ring.
            float bw=size*.145f,bh=size*.095f,iy=cy-size*.18f;
            p.setStrokeWidth(dp(2));p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);p.setColor(INK);
            c.drawRoundRect(cx-bw/2,iy-bh/2,cx+bw/2,iy+bh/2,dp(2),dp(2),p);
            c.drawLine(cx+bw/2+dp(2),iy-dp(2),cx+bw/2+dp(2),iy+dp(2),p);
            p.setStyle(Paint.Style.FILL);p.setTypeface(Typeface.create("sans-serif",Typeface.BOLD));p.setTextAlign(Paint.Align.CENTER);p.setTextSize(size*.225f);c.drawText(DeviceStats.percentLabel(level),cx,cy+size*.14f,p);
        }
    }

    private final class UsageBar extends View {
        private int level=-1; private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        UsageBar(Context c){super(c);setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);}
        void setLevel(int l){level=l;setContentDescription(l<0?"Storage usage unavailable":l+" percent storage used");invalidate();}
        @Override protected void onDraw(Canvas c){float r=getHeight()/2f;p.setColor(Color.rgb(194,209,230));c.drawRoundRect(new RectF(0,0,getWidth(),getHeight()),r,r,p);
            if(level>0){p.setColor(BLUE);float end=getWidth()*Math.min(100,level)/100f;c.drawRoundRect(new RectF(0,0,end,getHeight()),r,r,p);}}
    }

    private final class IconView extends View {
        private final String kind; private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        IconView(Context c,String k,int color){super(c);kind=k;p.setColor(color);setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);}
        private void line(Canvas c,float...xy){Path path=new Path();path.moveTo(xy[0],xy[1]);for(int i=2;i<xy.length;i+=2)path.lineTo(xy[i],xy[i+1]);c.drawPath(path,p);}
        @Override protected void onDraw(Canvas canvas){super.onDraw(canvas);
            canvas.save();float size=Math.min(getWidth(),getHeight());canvas.translate((getWidth()-size)/2,(getHeight()-size)/2);canvas.scale(size/24f,size/24f);
            p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.8f);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);
            switch(kind) {
                case "pulse":line(canvas,1,13,6,13,9,4,12,20,15,10,17,13,23,13);break;
                case "menu":p.setStyle(Paint.Style.FILL);for(int y=8;y<=16;y+=4)canvas.drawCircle(12,y,1,p);break;
                case "storage":line(canvas,3,14,5,5,19,5,21,14,21,20,3,20,3,14,21,14);canvas.drawLine(16,17,18,17,p);break;
                case "temperature":canvas.drawRoundRect(new RectF(9,2,15,15),3,3,p);canvas.drawCircle(12,18,4,p);canvas.drawLine(12,7,12,18,p);break;
                case "memory":canvas.drawRoundRect(new RectF(5,6,19,18),2,2,p);for(int a=7;a<=17;a+=5){canvas.drawLine(a,3,a,6,p);canvas.drawLine(a,18,a,21,p);}canvas.drawLine(2,9,5,9,p);canvas.drawLine(19,9,22,9,p);canvas.drawLine(2,15,5,15,p);canvas.drawLine(19,15,22,15,p);canvas.drawRect(9,10,15,14,p);break;
                case "battery":canvas.drawRoundRect(new RectF(3,7,20,17),2,2,p);canvas.drawLine(22,10,22,14,p);line(canvas,8,12,11,12,12,9,14,15,16,12);break;
                case "network":canvas.drawArc(new RectF(2,7,22,24),203,134,false,p);canvas.drawArc(new RectF(6,11,18,23),205,130,false,p);canvas.drawCircle(12,19,1,p);break;
                case "motion":line(canvas,2,12,6,12,9,5,12,19,16,8,18,12,22,12);break;
                case "phone":canvas.drawRoundRect(new RectF(6,2,18,22),2,2,p);canvas.drawLine(10,19,14,19,p);break;
            }canvas.restore();
        }
    }
}
