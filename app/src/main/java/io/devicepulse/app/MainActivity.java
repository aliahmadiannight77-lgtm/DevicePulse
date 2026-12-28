package io.devicepulse.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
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

public final class MainActivity extends Activity {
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
            temperatureValue, temperatureStatus, ramValue, ramUsed, modelValue, androidValue, buildValue;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        buildUi();
        refresh(false);
    }

    private int dp(float v) { return Math.round(v*getResources().getDisplayMetrics().density); }
    private LinearLayout col() {
        LinearLayout l=new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); return l;
    }
    private LinearLayout row() {
        LinearLayout l=new LinearLayout(this); l.setOrientation(LinearLayout.HORIZONTAL); l.setGravity(Gravity.CENTER_VERTICAL); return l;
    }
    private TextView text(String value, float size, int color, boolean bold) {
        TextView t=new TextView(this);
        t.setText(value); t.setTextSize(size); t.setTextColor(color);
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
        TextView title=text("DevicePulse",23,INK,true);
        LinearLayout.LayoutParams titleP=new LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,1);titleP.leftMargin=dp(12);top.addView(title,titleP);
        IconView menu=new IconView(this,"menu",INK);menu.setBackground(pressed(BG,22));menu.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);menu.setContentDescription("More options");menu.setOnClickListener(v->showMenu(menu));menu.setFocusable(true);
        top.addView(menu,new LinearLayout.LayoutParams(dp(48),dp(48)));
        root.addView(top,new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,dp(62)));

        ScrollView scroll=new ScrollView(this); scroll.setFillViewport(true); scroll.setClipToPadding(false);scroll.setVerticalScrollBarEnabled(false);
        LinearLayout content=col();content.setPadding(dp(14),dp(4),dp(14),dp(20)); content.setClipToPadding(false);
        scroll.addView(content,new ScrollView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(scroll,new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,0,1));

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
        storageValue=text("—",12,INK,false);
        sectionTitle(storage,"Storage","storage",storageValue);
        gap(storage,12);
        storageBar=new UsageBar(this);
        storage.addView(storageBar,new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,dp(15)));
        gap(storage,8);
        storageUsed=text("—",13,INK,false); storage.addView(storageUsed);

        gap(content,11);
        LinearLayout pair=row();
        pair.setGravity(Gravity.TOP);
        LinearLayout temp=col(); temp.setBackground(rounded(CARD,17,LINE));temp.setElevation(dp(1.5f));pad(temp,13,13);
        LinearLayout.LayoutParams half=new LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,1);
        half.rightMargin=dp(5); pair.addView(temp,half);
        sectionTitle(temp,"Temperature","temperature",null); gap(temp,11);
        temperatureValue=text("—",21,BLUE_TEXT,true);temperatureValue.setGravity(Gravity.CENTER);
        temp.addView(temperatureValue,new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.WRAP_CONTENT));
        gap(temp,7);temperatureStatus=text("—",13,INK,false);temperatureStatus.setGravity(Gravity.CENTER);temp.addView(temperatureStatus,new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout memory=col();memory.setBackground(rounded(CARD,17,LINE));memory.setElevation(dp(1.5f));pad(memory,13,13);
        LinearLayout.LayoutParams half2=new LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,1);half2.leftMargin=dp(5);pair.addView(memory,half2);
        sectionTitle(memory,"Memory (RAM)","memory",null);gap(memory,11);
        ramValue=text("—",18,BLUE_TEXT,true);ramValue.setGravity(Gravity.CENTER);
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

        setContentView(root);
    }

    private TextView infoRow(LinearLayout parent,String name,boolean divider) {
        LinearLayout r=row();r.setGravity(Gravity.TOP);r.setPadding(0,dp(7),0,dp(7));
        TextView label=text(name,14,INK,false);
        r.addView(label,new LinearLayout.LayoutParams(dp(112),ViewGroup.LayoutParams.WRAP_CONTENT));
        TextView value=text("—",14,INK,false);value.setGravity(Gravity.END);
        r.addView(value,new LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,1));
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
        temperatureValue.setText(DeviceStats.temperatureLabel(stats.temperature));
        temperatureStatus.setText(stats.tempStatus());
        if (stats.tempStatus().equals("Hot")) temperatureValue.setTextColor(Color.rgb(178,58,18)); else temperatureValue.setTextColor(BLUE_TEXT);
        ramValue.setText(DeviceStats.usageText(stats.ramTotal,stats.ramAvailable));
        int r=DeviceStats.usage(stats.ramTotal,stats.ramAvailable);ramUsed.setText(r>=0?r+"% used":"Unavailable");
        modelValue.setText(stats.model);androidValue.setText(stats.android);buildValue.setText(stats.build);
        if (user) Toast.makeText(this,"Device statistics refreshed",Toast.LENGTH_SHORT).show();
    }

    private void showMenu(View anchor) {
        PopupMenu m=new PopupMenu(this,anchor);
        m.getMenu().add("Battery details"); m.getMenu().add("Copy device report"); m.getMenu().add("About DevicePulse");
        m.setOnMenuItemClickListener(item->{
            String name=item.getTitle().toString();
            if(name.equals("Battery details")) {
                refresh(false);
                String v=stats.voltage>0?stats.voltage+" mV":"Unavailable";
                new AlertDialog.Builder(this).setTitle("Battery details")
                    .setMessage("Charge: "+DeviceStats.percentLabel(stats.batteryPercent)+"\nState: "+stats.state()+"\nTemperature: "+DeviceStats.temperatureLabel(stats.temperature)+"\nHealth: "+stats.healthLabel()+"\nVoltage: "+v+"\nTechnology: "+(stats.technology.isEmpty()?"Unavailable":stats.technology)+"\n\nTemperature is measured at the battery, not the CPU.")
                    .setPositiveButton("OK",null).show();
            } else if(name.equals("Copy device report")) {
                refresh(false);ClipboardManager c=(ClipboardManager)getSystemService(Context.CLIPBOARD_SERVICE);
                if(c!=null){c.setPrimaryClip(ClipData.newPlainText("DevicePulse",stats.report()));Toast.makeText(this,"Report copied",Toast.LENGTH_SHORT).show();}
            } else {
                new AlertDialog.Builder(this).setTitle("DevicePulse • 1.0")
                    .setMessage("Real-time device statistics. Native Android, no network connection, no tracking, no extra permissions.\n\nStorage reports the usable data partition. All usage figures come from Android; unavailable values are not estimated.")
                    .setPositiveButton("OK",null).show();
            }
            return true;
        });m.show();
    }

    @Override protected void onResume(){super.onResume();handler.removeCallbacks(ticker);handler.post(ticker);}
    @Override protected void onPause(){handler.removeCallbacks(ticker);super.onPause();}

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
                case "phone":canvas.drawRoundRect(new RectF(6,2,18,22),2,2,p);canvas.drawLine(10,19,14,19,p);break;
            }canvas.restore();
        }
    }
}
