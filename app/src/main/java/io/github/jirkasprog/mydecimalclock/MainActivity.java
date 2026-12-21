package io.github.jirkasprog.mydecimalclock;

import android.app.*;
import android.appwidget.AppWidgetManager;
import android.content.*;
import android.content.pm.PackageManager;
import android.content.res.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.os.*;
import android.view.*;
import android.view.accessibility.AccessibilityManager;
import android.widget.*;

public final class MainActivity extends Activity {
    private static final int INK=0xff091721, PANEL=0xff132936, TEAL=0xff61e5d2, GOLD=0xffffb95b;
    private static final int TEXT=0xfff3f5ef, SUB=0xffa4bac4, DIV=0xff2a4551;
    private static final int FILL=-1, WRAP=-2;
    private static final String APP="My Decimal Clock";
    private SharedPreferences prefs;
    private boolean cs, wide, full, resumed, first, toWidget, sweep, both, awake;
    private int mode;
    private long preview=-1;
    private float scale;
    private LinearLayout root, head, foot;
    private ClockCanvas face;
    private Dialog sheet;
    private int sheetId;
    private GestureDetector gesture;
    private final Runnable dimTools=()->{
        if(wide && resumed && sheet==null && !full && preview<0 && !getSystemService(AccessibilityManager.class).isTouchExplorationEnabled())
            immersive(true);
    };
    private final Runnable widgetCheck=()->{ if(resumed && sheetId==3 && sheet!=null) widgetPanel(); };
    private String tr(String cz,String en){ return cs?cz:en; }
    private int dp(float v){return Math.round(v*scale);}
    private LinearLayout.LayoutParams lp(int w,int h){return new LinearLayout.LayoutParams(w,h);}
    private LinearLayout.LayoutParams share(int h){return new LinearLayout.LayoutParams(0,h,1);}
    private LinearLayout box(boolean vertical){
        LinearLayout l=new LinearLayout(this);
        l.setOrientation(vertical?LinearLayout.VERTICAL:LinearLayout.HORIZONTAL);l.setGravity(Gravity.CENTER);
        return l;
    }
    private GradientDrawable shape(int color,float radius){
        GradientDrawable g=new GradientDrawable();g.setColor(color);g.setCornerRadius(dp(radius));return g;
    }
    private RippleDrawable tap(int color,float r){
        return new RippleDrawable(ColorStateList.valueOf(0x33b8edf1),shape(color,r),shape(0xffffffff,r));
    }
    private TextView text(String s,float size,int color,boolean bold){
        TextView t=new TextView(this);t.setText(s);t.setTextColor(color);t.setTextSize(size);
        t.setGravity(Gravity.CENTER_VERTICAL);t.setTypeface(Typeface.create(bold?"sans-serif-medium":"sans-serif",0));
        t.setIncludeFontPadding(true);return t;
    }
    private TextView button(String s,int bg,int color,Runnable click){
        TextView v=text(s,15,color,true);
        v.setGravity(Gravity.CENTER);v.setMinHeight(dp(48));v.setPadding(dp(9),dp(5),dp(9),dp(5));
        v.setBackground(tap(bg,15));action(v,click);return v;
    }
    private void action(View v,Runnable onClick){
        v.setFocusable(true);
        v.setOnClickListener(view->{view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);onClick.run();});
    }
    private View symbol(int type,String description,Runnable click){
        View icon=new Glyph(type);
        icon.setContentDescription(description);icon.setBackground(tap(Color.TRANSPARENT,24));
        action(icon,click);return icon;
    }
    private final class Glyph extends View {
        final Paint pen=new Paint(Paint.ANTI_ALIAS_FLAG);final int type;
        Glyph(int type){super(MainActivity.this);this.type=type;}
        @Override public CharSequence getAccessibilityClassName(){return "android.widget.Button";}
        @Override protected void onDraw(Canvas c){
            c.translate(getWidth()/2f,getHeight()/2f);c.scale(scale,scale);
            pen.setColor(type==3&&both?TEAL:TEXT);pen.setStyle(Paint.Style.STROKE);
            pen.setStrokeWidth(1.7f);pen.setStrokeJoin(Paint.Join.ROUND);pen.setStrokeCap(Paint.Cap.ROUND);
            if(type==0){
                for(int i=0;i<3;i++){float x=(i==1?4:-4),y=(i-1)*7;
                    c.drawLine(-9,y,x-3,y,pen);c.drawLine(x+3,y,9,y,pen);c.drawCircle(x,y,2.4f,pen);}
            }else if(type==1){
                c.drawRoundRect(-9,-9,-1,-1,1.8f,1.8f,pen);c.drawRoundRect(-9,2,-1,10,1.8f,1.8f,pen);
                c.drawRoundRect(2,2,10,10,1.8f,1.8f,pen);pen.setColor(TEAL);c.drawLine(2,-5,10,-5,pen);c.drawLine(6,-9,6,-1,pen);
            }else if(type==2){
                for(int i=0;i<4;i++){c.drawLine(-9,-4,-9,-9,pen);c.drawLine(-9,-9,-4,-9,pen);c.rotate(90);}
            }else if(type==3){
                c.drawCircle(-4,0,6.6f,pen);c.drawCircle(4,0,6.6f,pen);
            }else if(type==4){
                c.drawLine(-6,-6,6,6,pen);c.drawLine(-6,6,6,-6,pen);
            }
        }
    }

    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        scale=getResources().getDisplayMetrics().density;
        prefs=Prefs.get(this); first=!prefs.contains("language");cs=Prefs.cs(this);
        mode=prefs.getInt("mode",0);both=prefs.getBoolean("compare",false);
        sweep=prefs.getBoolean("sweep",true);awake=prefs.getBoolean("awake",false);
        wide=getResources().getConfiguration().orientation==Configuration.ORIENTATION_LANDSCAPE;
        if(b!=null){preview=b.getLong("preview",-1);full=b.getBoolean("full",false);}
        toWidget=getIntent().getBooleanExtra("widget_settings",false);
        getIntent().removeExtra("widget_settings");
        if(Build.VERSION.SDK_INT>=30){
            WindowManager.LayoutParams layout=getWindow().getAttributes();
            layout.layoutInDisplayCutoutMode=WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
            getWindow().setAttributes(layout);
            getWindow().setDecorFitsSystemWindows(false);
        }
        if(Build.VERSION.SDK_INT>=29)getWindow().setNavigationBarContrastEnforced(false);
        build();
        if(first)chooseLanguage();else if(toWidget){toWidget=false;widgetPanel();}
    }
    @Override public void onNewIntent(Intent intent){
        super.onNewIntent(intent);
        if(intent.getBooleanExtra("widget_settings",false)){
            if(first){toWidget=true;return;}
            immersive(false);widgetPanel();
        }
    }
    @Override public void onSaveInstanceState(Bundle b){
        b.putBoolean("full",full);b.putLong("preview",preview);super.onSaveInstanceState(b);
    }
    @Override public void onConfigurationChanged(Configuration c) {
        super.onConfigurationChanged(c);
        boolean rotate=wide!=(c.orientation==Configuration.ORIENTATION_LANDSCAPE);
        wide=c.orientation==Configuration.ORIENTATION_LANDSCAPE;
        scale=getResources().getDisplayMetrics().density;
        int open=sheetId;
        if(rotate)full=false;
        build();
        if(open==1)chooseLanguage();else if(open==2)settings();else if(open==3)widgetPanel();else if(open==4)explain();
    }
    @Override public void onPause(){
        resumed=false;root.removeCallbacks(dimTools);root.removeCallbacks(widgetCheck);face.running(false);super.onPause();
    }
    @Override public void onResume(){
        super.onResume();resumed=true;
        face.running(true);scheduleHide();
        if(sheetId==3)root.postDelayed(widgetCheck,250);
        if(ClockWidget.installed(this))ClockWidget.refresh(this);
    }
    @Override public void onDestroy(){
        if(sheet!=null)sheet.dismiss();
        if(root!=null){root.removeCallbacks(widgetCheck);root.removeCallbacks(dimTools);}
        super.onDestroy();
    }
    @Override public void onBackPressed(){
        if(full)immersive(false);else if(preview>=0)preview(-1);else super.onBackPressed();
    }
    private void scheduleHide(){
        root.removeCallbacks(dimTools);
        if(wide && !full && preview<0 && sheet==null && resumed)root.postDelayed(dimTools,6500);
    }
    @Override public void onUserInteraction(){super.onUserInteraction();if(root!=null)scheduleHide();}
    private void immersive(boolean enabled){
        full=enabled;int visibility=full?View.GONE:View.VISIBLE;
        head.setVisibility(visibility);foot.setVisibility(preview>=0?View.VISIBLE:visibility);
        if(Build.VERSION.SDK_INT>=30){
            WindowInsetsController c=getWindow().getInsetsController();
            if(c!=null){
                c.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
                if(full)c.hide(WindowInsets.Type.systemBars());else c.show(WindowInsets.Type.systemBars());
            }
        }else getWindow().getDecorView().setSystemUiVisibility(enabled?
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY|View.SYSTEM_UI_FLAG_FULLSCREEN|View.SYSTEM_UI_FLAG_HIDE_NAVIGATION:View.SYSTEM_UI_FLAG_VISIBLE);
        root.requestApplyInsets();scheduleHide();
    }
    private void setAwake(){
        if(awake)getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }
    private void selectMode(int n){
        if(n==mode)return;
        mode=n;prefs.edit().putInt("mode",n).apply();change();
    }
    private void toggle(){
        both=!both;prefs.edit().putBoolean("compare",both).apply();change();
    }
    private void preview(long at){
        preview=at;
        if(at>=0){both=true;full=false;}
        else both=prefs.getBoolean("compare",false);
        change();
    }
    private void change(){
        build();face.setAlpha(.30f);face.setScaleX(.98f);face.setScaleY(.98f);
        face.animate().alpha(1).scaleX(1).scaleY(1).setDuration(215).start();
    }
    private LinearLayout segments(){
        String[] names={tr("Obojí","Both"),tr("Digitální","Digital"),tr("Ručičky","Analog")};
        LinearLayout row=box(false);row.setPadding(dp(4),dp(4),dp(4),dp(4));row.setBackground(shape(PANEL,18));
        for(int i=0;i<3;i++){
            int index=i;
            TextView t=button(names[i],mode==i?0xff285058:Color.TRANSPARENT,mode==i?0xff8df5e5:SUB,()->selectMode(index));
            t.setSelected(mode==i); t.setTextSize(14);t.setPadding(0,0,0,0);t.setSingleLine();
            if(Build.VERSION.SDK_INT>=26)t.setAutoSizeTextTypeUniformWithConfiguration(9,14,1,android.util.TypedValue.COMPLEX_UNIT_SP);
            row.addView(t,share(dp(43)));
        }
        return row;
    }
    private void build(){
        if(root!=null){root.removeCallbacks(dimTools);root.removeCallbacks(widgetCheck);face.running(false);}
        root=box(true);root.setBackgroundColor(INK);
        if(Build.VERSION.SDK_INT>=30)root.setOnApplyWindowInsetsListener((v,i)->{
            Insets safe=i.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
            int edge=Math.max(safe.left,safe.right);
            v.setPadding(wide?edge:safe.left,safe.top,wide?edge:safe.right,safe.bottom);return i;
        });
        int panel=dp(wide?54:62);
        head=box(false);head.setPadding(dp(wide?8:12),0,dp(8),0);
        root.addView(head,lp(FILL,panel));
        if(!wide){
            ImageView mark=new ImageView(this);mark.setImageResource(R.drawable.clock_mark);
            mark.setContentDescription(tr("Jak funguje dekadický čas","How decimal time works"));action(mark,this::explain);
            head.addView(mark,lp(dp(50),dp(50)));
            TextView name=text(APP,19,TEXT,true);name.setSingleLine();
            if(Build.VERSION.SDK_INT>=26)name.setAutoSizeTextTypeUniformWithConfiguration(12,19,1,android.util.TypedValue.COMPLEX_UNIT_SP);
            action(name,this::explain);head.addView(name,share(dp(48)));
        }else{
            head.addView(segments(),share(dp(49)));
            View twin=symbol(3,tr("Porovnat časy","Compare times"),this::toggle);twin.setSelected(both);
            head.addView(twin,lp(dp(49),dp(48)));
            head.addView(symbol(2,tr("Celá obrazovka","Full screen"),()->immersive(true)),lp(dp(48),dp(48)));
        }
        head.addView(symbol(1,tr("Widgety na plochu","Home screen widgets"),this::widgetPanel),lp(dp(48),dp(48)));
        head.addView(symbol(0,tr("Nastavení","Settings"),this::settings),lp(dp(48),dp(48)));
        face=new ClockCanvas(this);face.compare=both;face.mode=mode;face.sweep=sweep;face.preview=preview;
        root.addView(face,new LinearLayout.LayoutParams(FILL,0,1));
        gesture=new GestureDetector(this,new GestureDetector.SimpleOnGestureListener(){
            @Override public boolean onDown(MotionEvent e){return true;}
            @Override public boolean onSingleTapUp(MotionEvent e){return face.performClick();}
            @Override public void onLongPress(MotionEvent e){explain();}
            @Override public boolean onFling(MotionEvent a,MotionEvent b,float vx,float vy){
                if(a==null || Math.abs(vx)<=Math.abs(vy) || Math.abs(b.getX()-a.getX())<dp(38))return false;
                selectMode((mode+(vx<0?1:2))%3);return true;
            }
        });
        face.setOnTouchListener((v,e)->gesture.onTouchEvent(e));action(face,()->immersive(!full));
        foot=box(true);foot.setPadding(dp(18),0,dp(18),dp(12));
        root.addView(foot,lp(FILL,WRAP));
        if(preview>=0)foot.addView(button(tr("Náhled  ·  Zpět na živý čas","Preview  ·  Return to live time"),0xff473627,GOLD,()->preview(-1)),lp(FILL,dp(48)));
        if(!wide){
            LinearLayout actions=box(false);
            TextView compare=button(both?tr("Jen dekadický čas","Decimal only"):tr("Porovnat oba časy","Compare both clocks"),Color.TRANSPARENT,TEAL,this::toggle);
            compare.setSelected(both);
            actions.addView(symbol(3,tr("Přepnout porovnání","Toggle comparison"),this::toggle),lp(dp(47),dp(48)));
            actions.addView(compare,share(dp(50)));
            actions.addView(symbol(2,tr("Celá obrazovka","Full screen"),()->immersive(true)),lp(dp(48),dp(48)));
            foot.addView(actions,lp(FILL,dp(60)));foot.addView(segments(),lp(FILL,dp(52)));
        }else if(preview<0)foot.setPadding(0,0,0,0);
        setContentView(root);setAwake();immersive(full);face.running(resumed);
    }
    private void closePanel(){
        if(sheet!=null)sheet.dismiss();
    }
    private LinearLayout panel(int id,String title,boolean closeable){
        closePanel();root.removeCallbacks(dimTools);
        final Dialog dialog=new Dialog(this,android.R.style.Theme_Material_Dialog_NoActionBar);
        sheet=dialog;sheetId=id;
        dialog.setCancelable(closeable);dialog.setCanceledOnTouchOutside(closeable);
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(false);
        LinearLayout l=box(true);l.setGravity(Gravity.TOP|Gravity.START);
        l.setPadding(dp(22),dp(15),dp(22),dp(23));
        GradientDrawable bg=shape(0xff102431,24);bg.setStroke(dp(1),0xff2a4551);
        scroll.setBackground(bg);scroll.setClipToOutline(true);
        scroll.addView(l,new ScrollView.LayoutParams(FILL,WRAP));
        LinearLayout titleRow=box(false);
        titleRow.addView(text(title,21,TEXT,true),share(WRAP));
        if(closeable)titleRow.addView(symbol(4,tr("Zavřít","Close"),this::closePanel),lp(dp(44),dp(46)));
        l.addView(titleRow,lp(FILL,WRAP));
        dialog.setContentView(scroll);
        Window window=dialog.getWindow();window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));window.setDimAmount(.65f);
        dialog.setOnDismissListener(ignore->{
            if(sheet==dialog){
                sheet=null;sheetId=0;scheduleHide();
            }
        });
        dialog.show();
        int screen=getResources().getDisplayMetrics().widthPixels;
        window.setLayout(Math.min(screen-dp(24),dp(456)),WRAP);
        return l;
    }
    private void paragraph(LinearLayout l,String message){
        TextView t=text(message,15,SUB,false);t.setLineSpacing(dp(2),1);
        t.setPadding(0,dp(9),0,dp(9));l.addView(t,lp(FILL,WRAP));
    }
    private void heading(LinearLayout l,String label){
        TextView t=text(label,13,TEAL,true);t.setLetterSpacing(.055f);
        t.setPadding(0,dp(16),0,dp(5));l.addView(t,lp(FILL,WRAP));
    }
    private void row(LinearLayout parent,String label,boolean primary,Runnable onClick){
        LinearLayout.LayoutParams spec=lp(FILL,WRAP);spec.topMargin=dp(10);
        parent.addView(button(label,primary?TEAL:0xff203d4a,primary?INK:TEXT,onClick),spec);
    }
    private void lang(LinearLayout parent){
        LinearLayout items=box(false);
        for(String code:new String[]{"cs","en"}){
            boolean chosen=!first && cs==code.equals("cs");
            TextView t=button(code.equals("cs")?"Čeština":"English",chosen?TEAL:0xff23404b,chosen?INK:TEXT,()->{
                boolean welcome=first;
                prefs.edit().putString("language",code).apply();cs=code.equals("cs");first=false;
                closePanel();build();ClockWidget.refresh(this);
                if(toWidget){toWidget=false;widgetPanel();}else if(!welcome)settings();
            });
            LinearLayout.LayoutParams params=share(WRAP);params.setMargins(dp(2),dp(7),dp(2),0);
            t.setSelected(chosen);items.addView(t,params);
        }
        parent.addView(items,lp(FILL,WRAP));
    }
    private void chooseLanguage(){
        LinearLayout l=panel(1,APP,false);
        TextView txt=text("12:00:00   →   50:0:0",25,GOLD,false);
        txt.setGravity(Gravity.CENTER);l.addView(txt,lp(FILL,dp(69)));
        paragraph(l,"Zvolte jazyk  /  Choose your language");
        lang(l);
    }
    private void option(LinearLayout parent,String name,String key,boolean checked,Runnable apply){
        Switch sw=new Switch(this);sw.setText(name);sw.setChecked(checked);sw.setTextColor(TEXT);sw.setTextSize(15);
        sw.setMinHeight(dp(54));sw.setSwitchPadding(dp(12));
        sw.setThumbTintList(new ColorStateList(new int[][]{{android.R.attr.state_checked},{}},new int[]{TEAL,SUB}));
        sw.setTrackTintList(new ColorStateList(new int[][]{{android.R.attr.state_checked},{}},new int[]{0xff317974,DIV}));
        sw.setOnCheckedChangeListener((btn,on)->{prefs.edit().putBoolean(key,on).apply();apply.run();});
        parent.addView(sw,lp(FILL,WRAP));
    }
    private void scaleChoice(LinearLayout parent,String key,String firstLabel,String secondLabel){
        LinearLayout row=box(false);
        for(boolean choice:new boolean[]{false,true}){
            boolean selected=prefs.getBoolean(key,false)==choice;
            TextView t=button(choice?secondLabel:firstLabel,selected?GOLD:0xff23404b,selected?INK:TEXT,()->{
                if(prefs.getBoolean(key,false)==choice)return;
                prefs.edit().putBoolean(key,choice).apply();
                ClockWidget.refresh(this);
                build();
                settings();
            });
            t.setSelected(selected);
            LinearLayout.LayoutParams spec=share(WRAP);spec.setMargins(dp(2),dp(2),dp(2),dp(1));
            row.addView(t,spec);
        }
        parent.addView(row,lp(FILL,WRAP));
    }
    private void settings(){
        LinearLayout l=panel(2,tr("Nastavení","Settings"),true);
        boolean ten=Prefs.tenHours(this);
        heading(l,tr("HODIN ZA DEN","HOURS PER DAY"));
        scaleChoice(l,"tenHours","100 h","10 h");
        paragraph(l,ten
                ?tr("Poledne je 5:0:0. Jedna dekadická vteřina trvá 86,4 s.","Noon is 5:0:0. One decimal second lasts 86.4 s.")
                :tr("Poledne je 50:0:0. Jedna dekadická vteřina trvá 8,64 s.","Noon is 50:0:0. One decimal second lasts 8.64 s."));
        heading(l,tr("JEDNA OTÁČKA MALÉ RUČIČKY","ONE TURN OF THE HOUR HAND"));
        scaleChoice(l,"halfDay",tr("Celý den","Full day")+(ten?" · 10 h":" · 100 h"),
                tr("Půlden","Half day")+(ten?" · 5 h":" · 50 h"));
        paragraph(l,Prefs.halfDay(this)
                ?tr("Malá ručička oběhne ciferník dvakrát denně. V poledne míří znovu nahoru.",
                    "The hour hand turns twice a day. At noon it points straight up again.")
                :tr("Malá ručička oběhne ciferník jednou denně. V poledne míří dolů.",
                    "The hour hand turns once a day. At noon it points straight down."));
        heading(l,tr("ZOBRAZENÍ","DISPLAY"));
        option(l,tr("Porovnat oba časy","Compare both clocks"),"compare",both,()->{both=!both;build();});
        option(l,tr("Plynulý pohyb ručiček","Smooth hand movement"),"sweep",sweep,()->{sweep=!sweep;face.sweep=sweep;face.reset();});
        option(l,tr("Nechat displej zapnutý","Keep screen on"),"awake",awake,()->{awake=!awake;setAwake();});
        heading(l,tr("JAZYK","LANGUAGE"));lang(l);
        row(l,tr("Widgety na plochu","Home screen widgets"),false,this::widgetPanel);
        row(l,tr("Jak se čas počítá","How the clock works"),false,this::explain);
        row(l,tr("Vyzkoušet jiný čas","Try a different time"),false,this::pickTime);
        paragraph(l,tr("Klepnutím na hodiny skryjete ovládání. Tahem do strany změníte zobrazení.",
                "Tap the clock to hide the controls. Swipe sideways to change views."));
    }
    private void explain(){
        boolean ten=Prefs.tenHours(this);
        LinearLayout l=panel(4,ten?tr("Den má 10 hodin","A day has 10 hours"):tr("Den má 100 hodin","A day has 100 hours"),true);
        if(ten)paragraph(l,tr("Od půlnoci do půlnoci odměří tyto hodiny 1 000 stejných dílků. V poledne je přesně 5:0:0.",
                "The clock divides a day into 1,000 equal ticks. At noon it reads exactly 5:0:0."));
        else paragraph(l,tr("Od půlnoci do půlnoci odměří tyto hodiny 10 000 stejných dílků. V poledne je přesně 50:0:0.",
                "The clock divides a day into 10,000 equal ticks. At noon it reads exactly 50:0:0."));
        heading(l,tr("DEKADICKÝ ČAS","DECIMAL TIME"));
        if(ten)paragraph(l,tr("1 den = 10 hodin\n1 hodina = 10 minut = 2 h 24 min\n1 minuta = 10 vteřin = 14 min 24 s\n1 vteřina = 86,4 běžné sekundy",
                "1 day = 10 hours\n1 hour = 10 minutes = 2 h 24 min\n1 minute = 10 seconds = 14 min 24 s\n1 second = 86.4 standard seconds"));
        else paragraph(l,tr("1 den = 100 hodin\n1 hodina = 10 minut = 14 min 24 s\n1 minuta = 10 vteřin = 86,4 s\n1 vteřina = 8,64 běžné sekundy",
                "1 day = 100 hours\n1 hour = 10 minutes = 14 min 24 s\n1 minute = 10 seconds = 86.4 s\n1 second = 8.64 standard seconds"));
        heading(l,tr("JAK ČÍST CIFERNÍK","READING THE DIAL"));
        if(Prefs.halfDay(this)){
            String range=ten?"0–4":"00–49";
            paragraph(l,tr("Zlatá ručička oběhne stupnici "+range+" dvakrát za den. Od poledne k odečtené hodině přičtěte "+(ten?5:50)+". Bílá ukazuje minuty a tyrkysová vteřiny na vnitřní stupnici 0–9. Oblouk i číslice stále ukazují celý den.",
                    "The gold hand goes around the "+range+" scale twice a day. From noon, add "+(ten?5:50)+" to the hour. Read the white minute hand and turquoise second hand on the inner 0–9 scale. The rim and the digital time still track the full day."));
        }else if(ten)paragraph(l,tr("Všechny tři ručičky používají stupnici 0–9. Krátká zlatá ukazuje hodiny, bílá minuty a tyrkysová vteřiny. Oblouk ukazuje uplynulou část dne.",
                "All three hands use the same 0–9 scale. The short gold hand shows hours, the white hand minutes and the turquoise hand seconds. The rim shows the fraction of the day that has elapsed."));
        else paragraph(l,tr("Krátká zlatá ručička ukazuje hodiny na vnější stupnici 00–99. Bílá ukazuje minuty a tyrkysová vteřiny na vnitřní stupnici 0–9. Oblouk na okraji ukazuje uplynulou část dne.",
            "Read the short gold hand against the outer scale from 00 to 99. Read the white minute hand and turquoise second hand against the inner scale from 0 to 9. The rim shows the fraction of the day that has elapsed."));
        paragraph(l,tr("Oboje hodiny používají místní čas telefonu. Při změně letního času se posunou společně.",
                "Both clocks follow your phone’s local time, including daylight saving changes."));
        row(l,tr("Vyzkoušet jiný čas","Try a different time"),true,this::pickTime);
    }
    private void pickTime(){
        closePanel();
        long ms=preview>=0?preview:DecimalTime.at(System.currentTimeMillis()).dayMillis;
        TimePickerDialog picker=new TimePickerDialog(this,(v,h,m)->preview((h*60L+m)*60000),
                (int)(ms/3600000),(int)(ms/60000%60),true);
        picker.setTitle(tr("Běžný čas","Standard time"));
        picker.setButton(DialogInterface.BUTTON_POSITIVE,tr("Zobrazit","Show"),picker);
        picker.setButton(DialogInterface.BUTTON_NEGATIVE,tr("Zrušit","Cancel"),picker);
        root.removeCallbacks(dimTools);
        picker.setOnShowListener(dialog->root.removeCallbacks(dimTools));
        picker.setOnDismissListener(dialog->scheduleHide());
        picker.show();
    }
    private void widgetChoice(LinearLayout parent,Class<? extends ClockWidget> type,String name,DecimalTime time,boolean pin){
        LinearLayout row=box(false);
        row.setPadding(dp(9),dp(7),dp(12),dp(7));
        row.setBackground(pin?tap(0xff203d4a,16):shape(0xff203d4a,16));
        LinearLayout preview=box(false);
        if(type==ClockWidget.class){
            TextView digits=text(time.decimalText(),18,GOLD,true);
            digits.setGravity(Gravity.CENTER);preview.addView(digits,lp(FILL,WRAP));
        }else{
            boolean dual=type==DualWidget.class;
            int size=dp(dual?42:54);
            for(int i=0;i<(dual?2:1);i++){
                ImageView dial=new ImageView(this);
                dial.setImageBitmap(DialRenderer.widget(time,i==0,Prefs.halfDay(this),size));
                preview.addView(dial,lp(size,size));
            }
        }
        row.addView(preview,lp(dp(84),dp(54)));
        TextView label=text(name,15,TEXT,true);label.setPadding(dp(10),0,dp(5),0);
        row.addView(label,share(WRAP));
        if(pin){
            row.addView(text("+",24,TEAL,false),lp(WRAP,WRAP));
            row.setContentDescription(tr("Přidat na plochu, ","Add to home screen, ")+name);
            action(row,()->pin(type));
        }
        LinearLayout.LayoutParams spec=lp(FILL,WRAP);spec.topMargin=dp(8);
        parent.addView(row,spec);
    }
    private void widgetPanel(){
        LinearLayout l=panel(3,tr("Widgety na plochu","Home screen widgets"),true);
        boolean installed=ClockWidget.installed(this), live=LiveService.running(this);
        boolean pin=canPin();
        DecimalTime time=ClockWidget.now(this);
        if(!pin)paragraph(l,tr("Podržte volné místo na ploše, otevřete Widgety a vyberte si z nabídky My Decimal Clock.",
                "Long-press a blank area on your home screen, open Widgets and choose a My Decimal Clock widget."));
        widgetChoice(l,DecimalWidget.class,tr("Dekadický ciferník","Decimal dial"),time,pin);
        widgetChoice(l,DualWidget.class,tr("Dva ciferníky vedle sebe","Two dials side by side"),time,pin);
        widgetChoice(l,ClockWidget.class,tr("Digitální hodiny","Digital clock"),time,pin);
        heading(l,live?tr("ŽIVÝ ČAS JE ZAPNUTÝ","LIVE TIME IS ON"):tr("ŽIVÝ ČAS","LIVE TIME"));
        if(!installed)paragraph(l,tr("Po přidání klepněte na widget a zapněte živý čas.",
                    "Once added, tap the widget to enable live time."));
        String interval=Prefs.tenHours(this)?tr("86,4","86.4"):tr("8,64","8.64");
        paragraph(l,tr("Dekadický čas se mění po "+interval+" s. Běžný ciferník se aktualizuje každou sekundu. Živý čas používá trvalé oznámení a při zhasnutém displeji se pozastaví.",
            "Decimal time updates every "+interval+" seconds. The standard dial updates every second. Live time uses an ongoing notification and pauses when the display is off."));
        if(installed)row(l,live?tr("Vypnout živý čas","Turn off live time"):tr("Zapnout živý čas","Enable live time"),!live,()->{
            if(live){LiveService.stop(this);ClockWidget.refresh(this);widgetPanel();}
            else if(Build.VERSION.SDK_INT>=33 && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)
                requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},42);
            else startLive();
        });
        if(!live)paragraph(l,tr("Bez živého režimu vidíte poslední odečet. Šipkou na widgetu ho obnovíte.",
            "With live time off, the widget shows the last reading. Tap the refresh arrow to update it."));
    }
    private boolean canPin(){
        return Build.VERSION.SDK_INT>=26 && AppWidgetManager.getInstance(this).isRequestPinAppWidgetSupported();
    }
    private void pin(Class<? extends ClockWidget> type){
        try{
            if(canPin() && AppWidgetManager.getInstance(this).requestPinAppWidget(new ComponentName(this,type),null,null)){
                root.postDelayed(widgetCheck,1400);return;
            }
        }catch(IllegalStateException|SecurityException ignored){}
        toast(tr("Podržte plochu a zvolte Widgety → My Decimal Clock.","Long-press the home screen and select Widgets → My Decimal Clock."));
    }
    private void startLive(){
        if(!LiveService.start(this)){toast(tr("Přidejte nejprve widget na plochu a zkuste to znovu.","Add the widget to your home screen and try again."));}
        widgetPanel();
    }
    @Override public void onRequestPermissionsResult(int code,String[] names,int[] results){
        super.onRequestPermissionsResult(code,names,results);
        if(code==42 && results.length>0){
            if(results[0]!=PackageManager.PERMISSION_GRANTED)toast(tr("Bez oznámení vypnete živý čas v nastavení widgetu.","With notifications off, stop live time in widget settings."));
            startLive();
        }
    }
    private void toast(String message){Toast.makeText(this,message,Toast.LENGTH_LONG).show();}
}
