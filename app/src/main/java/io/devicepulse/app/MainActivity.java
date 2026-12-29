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
import android.graphics.LinearGradient;
import android.graphics.Shader;
import android.view.MotionEvent;
import java.text.SimpleDateFormat;
import java.util.Date;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.Drawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.graphics.drawable.RippleDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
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
    private final java.util.ArrayList<HistoryChart> historyCharts=new java.util.ArrayList<>();
    private long historyWindow=HistoryBuffer.WINDOW_MS;
    private boolean chartDetailScale=false;
    private final TextView[] rangeButtons=new TextView[4];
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
    // Translucent, layered water-glass on API 28+, with no realtime blur or GPU-heavy effects.
    private GradientDrawable waterGlass(int[] colors,float radius,int rim) {
        GradientDrawable d=new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,colors);
        d.setCornerRadius(dp(radius));d.setStroke(dp(1),rim);
        return d;
    }
    private LayerDrawable glassLayers(boolean selected) {
        int[] body=selected?new int[]{0xF8E7FCFF,0xFFA9E6FA,0xFF75C4ED}
                :new int[]{0xACFFFFFF,0x64EBF6FF,0x85D4E8FA};
        float radius=19;
        GradientDrawable base=waterGlass(body,radius,selected?0xE9FFFFFF:0xC4FFFFFF);
        GradientDrawable rim=waterGlass(new int[]{0x7CFFFFFF,0x02FFFFFF,0x14FFFFFF},
                radius-1,0x2096BEE8);
        LayerDrawable layers=new LayerDrawable(new Drawable[]{base,rim});
        layers.setLayerInset(1,dp(1),dp(1),dp(1),dp(1));
        return layers;
    }
    private RippleDrawable glassTab(boolean selected) {
        return new RippleDrawable(ColorStateList.valueOf(0x25006BA4),
                glassLayers(selected),rounded(Color.WHITE,19,0));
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
        root.setClipChildren(true);root.setClipToPadding(true);
        LinearLayout top=row(); top.setPadding(dp(18),0,dp(8),0);
        IconView logo=new IconView(this,"pulse",BLUE_TEXT);
        top.addView(logo,new LinearLayout.LayoutParams(dp(32),dp(32)));
        TextView title=text("DevicePulse",21,INK,true);
        LinearLayout.LayoutParams titleP=new LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,1);titleP.leftMargin=dp(12);top.addView(title,titleP);
        IconView menu=new IconView(this,"menu",INK);menu.setBackground(pressed(BG,22));menu.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);menu.setContentDescription("More options");menu.setOnClickListener(v->showMenu(menu));menu.setFocusable(true);
        top.addView(menu,new LinearLayout.LayoutParams(dp(48),dp(48)));
        root.addView(top,new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,dp(62)));

        // Four individually floating panels, no shared backing.
        // Keep the content viewport independently below the controls.
        LinearLayout tabStrip=row();
        tabStrip.setPadding(0,dp(5),0,dp(5));
        tabStrip.setClipChildren(false);tabStrip.setClipToPadding(false);
        // Keep the glass tabs above the scroll viewport in Android's Z order.
        // Elevation does not introduce a backing: the strip remains transparent.
        tabStrip.setElevation(dp(6));
        String[] names={"Home","Hardware","Sensors","History"};
        for(int i=0;i<names.length;i++){
            final int index=i;
            TextView t=text(names[i],12,INK,true);t.setGravity(Gravity.CENTER);t.setFocusable(true);
            t.setSingleLine(true);t.setEllipsize(TextUtils.TruncateAt.END);
            t.setAutoSizeTextTypeUniformWithConfiguration(10,12,1,TypedValue.COMPLEX_UNIT_SP);
            t.setPadding(dp(3),0,dp(3),0);
            t.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
            t.setOnClickListener(v->selectTab(index));tabs[i]=t;
            LinearLayout.LayoutParams tp=new LinearLayout.LayoutParams(0,dp(48),1);
            if(i>0)tp.leftMargin=dp(7);
            tabStrip.addView(t,tp);
        }
        LinearLayout.LayoutParams railP=new LinearLayout.LayoutParams(-1,-2);
        railP.setMargins(dp(14),dp(3),dp(14),dp(10));
        root.addView(tabStrip,railP);

        // Enforce a hard viewport boundary in addition to the parent clipping flags.
        // Card shadows and scrolled content must never draw into the navigation strip.
        FrameLayout viewport=new FrameLayout(this) {
            @Override protected void dispatchDraw(Canvas canvas) {
                int save=canvas.save();
                try {
                    canvas.clipRect(0,0,getWidth(),getHeight());
                    super.dispatchDraw(canvas);
                } finally {
                    canvas.restoreToCount(save);
                }
            }
        };
        viewport.setClipChildren(true);viewport.setClipToPadding(true);
        scroll=new ScrollView(this);
        scroll.setFillViewport(true);scroll.setClipChildren(true);
        scroll.setClipToPadding(true);scroll.setVerticalScrollBarEnabled(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        LinearLayout contentShell=col();contentShell.setPadding(dp(14),dp(4),dp(14),dp(22));contentShell.setClipToPadding(false);
        overviewPage=col();hardwarePage=col();sensorsPage=col();historyPage=col();
        contentShell.addView(overviewPage,new LinearLayout.LayoutParams(-1,-2));contentShell.addView(hardwarePage,new LinearLayout.LayoutParams(-1,-2));contentShell.addView(sensorsPage,new LinearLayout.LayoutParams(-1,-2));contentShell.addView(historyPage,new LinearLayout.LayoutParams(-1,-2));
        scroll.addView(contentShell,new ScrollView.LayoutParams(-1,-2));
        viewport.addView(scroll,new FrameLayout.LayoutParams(-1,-1));
        root.addView(viewport,new LinearLayout.LayoutParams(-1,0,1));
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
            history.add(new HistoryBuffer.Sample(now,stats.batteryPercent,stats.temperature,
                    HistoryBuffer.preciseUsage(stats.ramTotal,stats.ramAvailable),HistoryBuffer.preciseUsage(stats.storageTotal,stats.storageAvailable),
                    stats.voltage>0?stats.voltage/1000f:Float.NaN,
                    stats.currentMicroAmps==Integer.MIN_VALUE?Float.NaN:stats.currentMicroAmps/1000f));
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
            new AlertDialog.Builder(this).setTitle("DevicePulse • 1.4.3")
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
            tabs[i].setBackground(glassTab(i==index));
            tabs[i].setTextColor(i==index?0xFF073A65:INK);
            tabs[i].setElevation(i==index?dp(4):dp(2.5f));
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
        LinearLayout info=detailCard(page,"Live history","pulse");
        historySummary=text("Collecting readings…",14,INK,true);info.addView(historySummary);gap(info,6);
        info.addView(text("Real device readings every 5 seconds while open. Tap a chart to inspect a recorded point. Missing readings remain gaps.",12,MUTED,false));
        gap(info,12);
        LinearLayout ranges=row();
        long[] windows={60000L,300000L,900000L,HistoryBuffer.WINDOW_MS};
        String[] names={"1 min","5 min","15 min","30 min"};
        for(int i=0;i<names.length;i++){
            final long duration=windows[i];
            TextView button=text(names[i],12,BLUE_TEXT,true);
            button.setGravity(Gravity.CENTER);button.setMinHeight(dp(44));
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(44),1);
            if(i>0)lp.setMarginStart(dp(5));
            ranges.addView(button,lp);rangeButtons[i]=button;
            button.setOnClickListener(v->{historyWindow=duration;updateRanges();refreshCharts();});
        }
        info.addView(ranges);updateRanges();gap(info,8);
        android.widget.Switch scale=new android.widget.Switch(this);
        scale.setText("Detail scale for percentages");scale.setTextColor(MUTED);scale.setTextSize(12);scale.setMinHeight(dp(44));
        scale.setChecked(chartDetailScale);scale.setOnCheckedChangeListener((view,checked)->{chartDetailScale=checked;refreshCharts();});
        info.addView(scale);
        addChart(page,"Battery charge",0,BLUE,"%");
        addChart(page,"Battery temperature",1,0xFFCE661F,"°C");
        addChart(page,"RAM used",2,0xFF1368ED,"%");
        addChart(page,"Storage used",3,0xFF008D85,"%");
        addChart(page,"Battery voltage",4,0xFF245EA8,"V");
        addChart(page,"Battery current",5,0xFFB63F85,"mA");
        gap(page,14);
        Button share=new Button(this);share.setAllCaps(false);share.setText("Share history CSV");share.setTextColor(BLUE_TEXT);share.setBackground(pressed(0xFFDAE9FF,15));
        share.setOnClickListener(v->shareText("DevicePulse history",history.csv(System.currentTimeMillis())));page.addView(share,new LinearLayout.LayoutParams(-1,dp(48)));
        gap(page,8);
        Button clear=new Button(this);clear.setAllCaps(false);clear.setText("Clear history");clear.setTextColor(MUTED);clear.setBackground(pressed(CARD,15));
        clear.setOnClickListener(v->new AlertDialog.Builder(this).setTitle("Clear local history?").setMessage("Only the stored diagnostic readings will be removed.").setNegativeButton("Cancel",null).setPositiveButton("Clear",(d,w)->{history.clear();saveHistory();refreshCharts();}).show());
        page.addView(clear,new LinearLayout.LayoutParams(-1,dp(48)));
    }
    private void updateRanges(){
        long[] windows={60000L,300000L,900000L,HistoryBuffer.WINDOW_MS};
        for(int i=0;i<windows.length;i++){
            boolean active=historyWindow==windows[i];
            rangeButtons[i].setBackground(pressed(active?BLUE:0xFFE6EEFC,13));
            rangeButtons[i].setTextColor(active?Color.WHITE:BLUE_TEXT);
            rangeButtons[i].setSelected(active);
        }
    }
    /** Lightweight frosted-glass surface: native gradients, no bitmap blur or shaders beyond gradients. */
    private GradientDrawable spectrumSurface(boolean statsPanel){
        GradientDrawable d=new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                statsPanel?new int[]{0xFFF9FDFF,0xFFDEEDFF}:new int[]{0xFFF5FBFF,0xFFDCEEFF,0xFFF2F8FF});
        d.setCornerRadius(dp(statsPanel?17:23));d.setStroke(dp(1),Color.WHITE);return d;
    }
    private TextView statColumn(LinearLayout panel,String label){
        LinearLayout cell=col();cell.setGravity(Gravity.CENTER_HORIZONTAL);
        panel.addView(cell,new LinearLayout.LayoutParams(0,-2,1));
        TextView caption=text(label,11,MUTED,false);caption.setGravity(Gravity.CENTER);cell.addView(caption);
        gap(cell,5);
        TextView value=text("—",15,BLUE_TEXT,true);value.setGravity(Gravity.CENTER);cell.addView(value);
        return value;
    }
    private void addChart(LinearLayout page,String title,int metric,int color,String unit){
        gap(page,12);
        LinearLayout chart=card(page);
        chart.setBackground(spectrumSurface(false));chart.setElevation(dp(2));pad(chart,13,14);
        LinearLayout header=row();
        IconView icon=new IconView(this,metric==2?"memory":metric==3?"storage":metric==1?"temperature":"battery",BLUE_TEXT);
        header.addView(icon,new LinearLayout.LayoutParams(dp(26),dp(26)));
        LinearLayout heading=col();
        LinearLayout.LayoutParams titleParams=new LinearLayout.LayoutParams(0,-2,1);titleParams.leftMargin=dp(8);
        header.addView(heading,titleParams);
        heading.addView(text(title,15,INK,true));gap(heading,4);
        TextView subtitle=text("Last 30 minutes",11,MUTED,false);heading.addView(subtitle);
        TextView latest=text("—",22,BLUE_TEXT,true);latest.setGravity(Gravity.END|Gravity.CENTER_VERTICAL);
        latest.setMaxLines(1);latest.setAutoSizeTextTypeUniformWithConfiguration(13,22,1,android.util.TypedValue.COMPLEX_UNIT_SP);
        header.addView(latest,new LinearLayout.LayoutParams(dp(110),dp(34)));
        chart.addView(header);gap(chart,8);
        HistoryChart graph;
        TextView summary=text("No readings yet",11,MUTED,false);
        LinearLayout strip=row();strip.setBackground(spectrumSurface(true));pad(strip,6,9);
        TextView min=statColumn(strip,"Min"),mean=statColumn(strip,"Average"),max=statColumn(strip,"Max");
        graph=new HistoryChart(this,title,metric,color,unit,latest,summary,subtitle,min,mean,max);
        chart.addView(graph,new LinearLayout.LayoutParams(-1,dp(232)));
        gap(chart,8);chart.addView(strip,new LinearLayout.LayoutParams(-1,-2));gap(chart,8);
        chart.addView(summary);
        historyCharts.add(graph);
    }
    private void saveHistory(){
        if(historyPrefs!=null)historyPrefs.edit().putString("samples",history.serialize()).apply();
    }
    private void refreshCharts(){
        if(historySummary==null)return;
        long now=System.currentTimeMillis();
        List<HistoryBuffer.Sample> data=history.view(now);
        int shown=0;for(HistoryBuffer.Sample sample:data)if(sample.time>=now-historyWindow)shown++;
        historySummary.setText(shown+" readings in this range");
        for(HistoryChart chart:historyCharts)chart.setData(data,now);
    }
    private final class HistoryChart extends View{
        private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int metric,color;
        private final String label,unit;
        private final TextView latest,summary,subtitle,minLabel,meanLabel,maxLabel;
        private final Path linePath=new Path(),areaPath=new Path();
        private final RectF rect=new RectF();
        private ChartData data;
        private long selectedTime=-1;
        private float downX,downY;
        HistoryChart(Context context,String label,int metric,int color,String unit,TextView latest,TextView summary,TextView subtitle,TextView minLabel,TextView meanLabel,TextView maxLabel){
            super(context);this.label=label;this.metric=metric;this.color=color;this.unit=unit;this.latest=latest;this.summary=summary;
            this.subtitle=subtitle;this.minLabel=minLabel;this.meanLabel=meanLabel;this.maxLabel=maxLabel;
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);setClickable(true);
        }
        private String formatted(float value){
            if(!Float.isFinite(value))return "—";
            String format=metric==0?"%.0f":metric==4?"%.3f":metric==5?"%+.1f":"%.1f";
            return String.format(Locale.US,format,value)+" "+unit;
        }
        private String tick(float value){
            return String.format(Locale.US,metric==4?"%.2f":metric==1||(chartDetailScale&&(metric==2||metric==3))?"%.1f":"%.0f",Math.abs(value)<0.00001f?0f:value);
        }
        private String time(long millis,boolean precise){
            return new SimpleDateFormat(precise?"HH:mm:ss":"HH:mm",Locale.US).format(new Date(millis));
        }
        void setData(List<HistoryBuffer.Sample> values,long now){
            data=new ChartData(values,metric,now,historyWindow,chartDetailScale);
            if(selectedTime<data.start||selectedTime>data.end)selectedTime=-1;
            updateLabels();invalidate();
        }
        private void updateLabels(){
            ChartData.Point point=selectedTime<0?null:data.nearest(selectedTime);
            latest.setText(formatted(point==null?data.latest:point.value));
            long minutes=historyWindow/60000;
            subtitle.setText(point!=null?"Selected reading":"Last "+minutes+(minutes==1?" minute":" minutes"));
            minLabel.setText(formatted(data.min));meanLabel.setText(formatted(data.average));maxLabel.setText(formatted(data.max));
            String stats=data.count==0?"No valid readings in this range":
                "Min "+formatted(data.min)+"  ·  Max "+formatted(data.max)+"\nMean "+formatted(data.average)+"  ·  "+data.count+" samples";
            if(point!=null)stats=time(point.time,true)+" selected\n"+stats;
            else if(data.count>0){for(int i=data.points.size()-1;i>=0;i--){ChartData.Point last=data.points.get(i);if(Float.isFinite(last.value)){stats="Last sample "+time(last.time,true)+"\n"+stats;break;}}}
            summary.setText(data.count==0?"No valid readings in this range":data.count+" samples · "+(point!=null?time(point.time,true)+" selected":"Tap a point to inspect"));
            setContentDescription(label+": "+formatted(point==null?data.latest:point.value)+". "+stats);
        }
        private float left(){return dp(metric==5?49:metric==4?42:39);}
        private float right(){return getWidth()-dp(8);}
        private float x(long time){return left()+(right()-left())*(time-data.start)/(float)(data.end-data.start);}
        private float y(float v,float top,float bottom){return bottom-(bottom-top)*(v-data.lower)/(data.upper-data.lower);}
        @Override public boolean onTouchEvent(MotionEvent event){
            if(data==null||right()<=left())return false;
            switch(event.getActionMasked()){
                case MotionEvent.ACTION_DOWN:downX=event.getX();downY=event.getY();return true;
                case MotionEvent.ACTION_UP:
                    if(Math.abs(event.getX()-downX)<dp(12)&&Math.abs(event.getY()-downY)<dp(12)){
                        float position=Math.max(0,Math.min(1,(event.getX()-left())/(right()-left())));
                        ChartData.Point point=data.nearest(data.start+Math.round(position*(data.end-data.start)));
                        selectedTime=point==null||point.time==selectedTime?-1:point.time;
                        updateLabels();invalidate();performClick();
                    }
                    return true;
                case MotionEvent.ACTION_CANCEL:return true;
                default:return true;
            }
        }
        @Override public boolean performClick(){super.performClick();return true;}
        @Override protected void onDraw(Canvas c){
            super.onDraw(c);if(data==null)return;
            float left=left(),right=right(),top=dp(42),bottom=getHeight()-dp(29);
            if(right<=left||bottom<=top)return;
            p.setShader(null);p.setTextSize(dp(10));p.setTypeface(Typeface.create("sans-serif",Typeface.NORMAL));
            p.setStyle(Paint.Style.FILL);p.setStrokeWidth(dp(1));
            // Tinted glass plot area, a simple gradient rather than a GPU-intensive blur.
            rect.set(left,top,right,bottom);
            p.setShader(new LinearGradient(left,top,right,bottom,0xFFF5FBFF,0xFFC9E2FF,Shader.TileMode.CLAMP));
            c.drawRoundRect(rect,dp(12),dp(12),p);p.setShader(null);
            p.setColor(0xBFFFFFFF);p.setStyle(Paint.Style.STROKE);c.drawRoundRect(rect,dp(12),dp(12),p);p.setStyle(Paint.Style.FILL);
            int steps=Math.min(8,Math.max(1,Math.round((data.upper-data.lower)/data.step)));
            for(int i=0;i<=steps;i++){
                float value=data.upper-(data.upper-data.lower)*i/steps,yy=y(value,top,bottom);
                p.setColor(0xFFB7D0F0);c.drawLine(left,yy,right,yy,p);
                p.setColor(MUTED);p.setTextAlign(Paint.Align.RIGHT);c.drawText(tick(value)+(unit.equals("%")?"%":""),left-dp(5),yy+dp(3),p);
            }
            int timeSteps=(right-left)>dp(235)&&historyWindow>60000?4:2;
            for(int i=0;i<=timeSteps;i++){
                float xx=left+(right-left)*i/timeSteps;p.setColor(0x55B1C9E9);c.drawLine(xx,top,xx,bottom,p);
                p.setColor(MUTED);p.setTextAlign(i==0?Paint.Align.LEFT:i==timeSteps?Paint.Align.RIGHT:Paint.Align.CENTER);
                c.drawText(time(data.start+(data.end-data.start)*i/timeSteps,historyWindow<=60000),xx,bottom+dp(17),p);
            }
            c.save();c.clipRect(left,top,right,bottom);
            linePath.reset();areaPath.reset();ChartData.Point previous=null;
            float lastX=0;int segmentCount=0;
            ChartData.Point latestPoint=null;
            for(ChartData.Point point:data.points){
                if(!Float.isFinite(point.value)||!ChartData.connected(previous,point)){
                    if(segmentCount>0)drawSegment(c,linePath,areaPath,lastX,bottom,top,segmentCount);
                    linePath.reset();areaPath.reset();segmentCount=0;
                }
                if(Float.isFinite(point.value)){
                    float xx=x(point.time),yy=y(point.value,top,bottom);
                    if(segmentCount==0){linePath.moveTo(xx,yy);areaPath.moveTo(xx,bottom);areaPath.lineTo(xx,yy);}
                    else{linePath.lineTo(xx,yy);areaPath.lineTo(xx,yy);}
                    lastX=xx;segmentCount++;latestPoint=point;
                }
                previous=point;
            }
            if(segmentCount>0)drawSegment(c,linePath,areaPath,lastX,bottom,top,segmentCount);
            p.setStyle(Paint.Style.FILL);p.setShader(null);p.setColor(color);
            // Preserve individual observations; only draw prominent markers when the chart is sparse.
            for(ChartData.Point point:data.points)if(Float.isFinite(point.value))
                c.drawCircle(x(point.time),y(point.value,top,bottom),dp(data.count<45?2.1f:0.9f),p);
            ChartData.Point selected=selectedTime<0?null:data.nearest(selectedTime);
            ChartData.Point focus=selected!=null?selected:latestPoint;
            if(focus!=null){
                float xx=x(focus.time),yy=y(focus.value,top,bottom);
                p.setColor(0xAA4289EF);p.setStrokeWidth(dp(1));c.drawLine(xx,top,xx,bottom,p);
                p.setColor((color&0xFFFFFF)|0x28000000);c.drawCircle(xx,yy,dp(9),p);
                p.setColor(Color.WHITE);c.drawCircle(xx,yy,dp(5.5f),p);
                p.setColor(color);c.drawCircle(xx,yy,dp(3.2f),p);
            }
            c.restore();
            // The marker is clamped inside the visible plot, and the tooltip occupies reserved top space.
            if(focus!=null)drawTooltip(c,focus,left,right);
            if(data.count==0){
                p.setColor(MUTED);p.setTypeface(Typeface.DEFAULT);p.setTextSize(dp(12));p.setTextAlign(Paint.Align.CENTER);
                c.drawText("No valid readings yet",(left+right)/2,(top+bottom)/2,p);
            }
        }
        private void drawTooltip(Canvas c,ChartData.Point point,float left,float right){
            p.setTypeface(Typeface.create("sans-serif",Typeface.BOLD));p.setTextSize(dp(12));p.setTextAlign(Paint.Align.CENTER);
            String value=formatted(point.value),timestamp=time(point.time,true);
            float w=Math.min(right-left,Math.max(dp(72),p.measureText(value)+dp(18)));
            float cx=Math.max(left+w/2,Math.min(right-w/2,x(point.time)));
            rect.set(cx-w/2,dp(2),cx+w/2,dp(36));
            p.setColor(0xFFF9FDFF);p.setStyle(Paint.Style.FILL);c.drawRoundRect(rect,dp(10),dp(10),p);
            p.setColor(0xFFADCEF5);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(dp(1));c.drawRoundRect(rect,dp(10),dp(10),p);
            p.setStyle(Paint.Style.FILL);p.setColor(INK);c.drawText(value,cx,dp(15),p);
            p.setTypeface(Typeface.DEFAULT);p.setTextSize(dp(10));p.setColor(MUTED);c.drawText(timestamp,cx,dp(28),p);
        }
        private void drawSegment(Canvas c,Path line,Path area,float lastX,float bottom,float top,int count){
            if(count<2)return;
            area.lineTo(lastX,bottom);area.close();
            p.setStyle(Paint.Style.FILL);
            p.setShader(new LinearGradient(0,top,0,bottom,(color&0xFFFFFF)|0x66000000,(color&0xFFFFFF)|0x08000000,Shader.TileMode.CLAMP));
            c.drawPath(area,p);p.setShader(null);
            p.setColor(0xDDFFFFFF);p.setStyle(Paint.Style.STROKE);p.setStrokeJoin(Paint.Join.ROUND);p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeWidth(dp(4.5f));c.drawPath(line,p);
            p.setColor(color);p.setStrokeWidth(dp(2.7f));c.drawPath(line,p);p.setStyle(Paint.Style.FILL);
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
