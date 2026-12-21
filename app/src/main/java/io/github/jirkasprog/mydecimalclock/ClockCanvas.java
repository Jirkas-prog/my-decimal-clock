package io.github.jirkasprog.mydecimalclock;

import android.content.Context;
import android.graphics.*;
import android.view.View;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

/** Both faces are computed from the same clock reading, including during a rotation. */
final class ClockCanvas extends View {
    private static final int GOLD = 0xffffb95b, MINT = 0xff61e5d2, WHITE = 0xfff3f5ef;
    private static final int MUTED = 0xff9cb2be;
    private static final Typeface MED = Typeface.create("sans-serif-medium", Typeface.NORMAL);
    private static final Typeface REG = Typeface.create("sans-serif", Typeface.NORMAL);
    private static final Typeface NUM = Typeface.create("sans-serif-light", Typeface.NORMAL);
    private static final String[] DECADES = {"00","10","20","30","40","50","60","70","80","90"};
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
    private final RectF rect = new RectF();
    private final Bitmap[] plates = new Bitmap[2];
    private final Paint image = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final SimpleDateFormat dateFormat;
    private final boolean cs, tenHours;
    private final float dp;
    int mode;
    boolean compare, sweep, active;
    long preview = -1;
    private long dateKey = Long.MIN_VALUE, textKey = Long.MIN_VALUE;
    private String date="", dec="", regular="";
    private Shader background;
    private final Runnable tick = this::invalidate;
    ClockCanvas(Context context) {
        super(context);
        dp = getResources().getDisplayMetrics().density;
        cs = Prefs.cs(context);
        tenHours = Prefs.tenHours(context);
        dateFormat = new SimpleDateFormat(cs ? "EEEE d. MMMM" : "EEEE, MMMM d", cs ? new Locale("cs","CZ") : Locale.ENGLISH);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
        setClickable(true);
    }

    void reset() {
        dateKey = textKey = Long.MIN_VALUE;
        removeCallbacks(tick);
        invalidate();
    }
    void running(boolean value) {
        active = value;
        reset();
    }
    @Override protected void onDetachedFromWindow() {
        removeCallbacks(tick);
        plates[0] = plates[1] = null;
        super.onDetachedFromWindow();
    }
    @Override protected void onSizeChanged(int w,int h,int ow,int oh) {
        super.onSizeChanged(w,h,ow,oh);
        if (w*h>0) background = new RadialGradient(w*.5f,h*.43f, Math.max(w,h)*.69f,
            new int[]{0xff13303c,0xff0b1c28,0xff091721}, new float[]{0,.65f,1}, Shader.TileMode.CLAMP);
    }

    private void label(Canvas c, String text, float x, float y, float size, int color, Typeface font, float tracking) {
        p.setShader(null); p.setStyle(Paint.Style.FILL); p.setTextAlign(Paint.Align.CENTER);
        p.setTypeface(font); p.setTextSize(size); p.setLetterSpacing(tracking); p.setColor(color);
        c.drawText(text,x,y-(p.descent()+p.ascent())/2,p);
    }
    private void line(Canvas c, float x, float y, float xx, float yy, float width, int color) {
        p.setShader(null); p.setColor(color); p.setStrokeWidth(width); p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND); c.drawLine(x,y,xx,yy,p);
    }
    private void dot(Canvas c, float x, float y, float r, int color) {
        p.setShader(null);p.setColor(color);p.setStyle(Paint.Style.FILL);c.drawCircle(x,y,r,p);
    }
    private void ring(Canvas c,float r,float w,int color) {
        p.setShader(null);p.setColor(color);p.setStrokeWidth(w);p.setStyle(Paint.Style.STROKE);c.drawCircle(0,0,r,p);
    }

    // Only the hands and the elapsed arc move. Keep the 100 etched ticks and labels off the hot path.
    private Bitmap plate(boolean decimal,int px) {
        int which=decimal ? 0 : 1;
        Bitmap cached=plates[which];
        if (cached!=null && cached.getWidth()==px) return cached;
        Bitmap b = Bitmap.createBitmap(px,px,Bitmap.Config.ARGB_8888);
        Canvas c=new Canvas(b); c.translate(px*.5f,px*.5f); c.scale(px/400f,px/400f);
        int theme=decimal ? GOLD : MINT;
        dot(c,0,2,197,0xff08151f);
        p.setShader(new RadialGradient(-32,-58,245,new int[]{0xff173744,0xff122a36,0xff0c202c},null,Shader.TileMode.CLAMP));
        c.drawCircle(0,0,189,p); p.setShader(null);
        ring(c,195,1.5f,0xff28404b);
        ring(c,187,1,0xff233c47);
        int n=decimal?100:60, group=decimal?10:5, count=decimal?10:12;
        for(int i=0;i<n;i++) {
            boolean major=i%group==0, middle=decimal && i%10==5;
            c.save();c.rotate(i*360f/n);
            line(c,0,-177,0,major?-161:middle?-166:-171,major?3.4f:middle?2.35f:1.55f,
                major?theme:middle?0xff8199a2:0xff536f7d);
            c.restore();
        }
        for(int i=0;i<count;i++) {
            double a=2*Math.PI*i/count;
            float x=(float)Math.sin(a),y=-(float)Math.cos(a);
            String h=decimal?(tenHours?Integer.toString(i):DECADES[i]):Integer.toString(i==0?12:i);
            label(c,h,x*141,y*141,decimal?24:26,WHITE,MED,0);
        }
        ring(c,114,.9f,0xff2b4854);
        for(int i=0;i<count;i++) {
            double a=2*Math.PI*i/count;
            float x=(float)Math.sin(a),y=-(float)Math.cos(a);
            dot(c,x*114,y*114,1.95f,0xff557380);
            // On a ten-hour dial all three hands share one scale.
            if(decimal && tenHours)continue;
            label(c,decimal?Integer.toString(i):Integer.toString(i*5),x*97,y*97,15.2f,
                    decimal?0xff81cfc8:0xff9eb8c5,REG,0);
        }
        plates[which]=b;
        return b;
    }
    private void dial(Canvas c, DecimalTime t, boolean decimal,float x,float y,float diameter) {
        int px=Math.max(16,Math.min(1900,Math.round(diameter)));
        Bitmap b=plate(decimal,px);
        rect.set(x-diameter*.5f,y-diameter*.5f,x+diameter*.5f,y+diameter*.5f);
        c.drawBitmap(b,null,rect,image);
        c.save();c.translate(x,y);c.scale(diameter/400,diameter/400);
        int theme=decimal?GOLD:MINT;
        rect.set(-191,-191,191,191);
        p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(3.4f);p.setColor(theme);p.setStrokeCap(Paint.Cap.ROUND);
        c.drawArc(rect,-90,360*(float)t.dayFraction,false,p);
        for(int hand=0; hand<3;hand++) {
            double turn=t.handTurns(decimal,hand);
            if(!sweep && hand==2) {
                int div=decimal?10:60;
                turn=Math.floor(turn*div+1e-8)/div;
            }
            c.save(); c.rotate((float)(360*turn));
            if(hand==0) {
                line(c,1,12,1,-77,14,0x50000910);line(c,0,9,0,-78,10.6f,theme);
            } else if(hand==1) {
                line(c,1,12,1,-123,9,0x63000910);line(c,0,10,0,-124,6,WHITE);
            } else {
                int accent=decimal?MINT:GOLD;
                line(c,0,29,0,-161,2.4f,accent);dot(c,0,29,4.2f,accent);
            }
            c.restore();
        }
        dot(c,0,0,9,0xff06141d);dot(c,0,0,6.6f,theme);dot(c,0,0,2.7f,0xff102630);
        c.restore();
    }

    private void digital(Canvas c,String s,float x,float y,float w,float h,boolean decimal) {
        // Fixed character cells prevent shifts when a digit changes.
        int digits=s.length()-2;
        float size=Math.min(h*.98f,w/(digits*.586f+.57f));
        float dx=.586f*size, sep=.285f*size, total=digits*dx+2*sep;
        float start=x-total/2;
        for(int j=0;j<s.length();j++) {
            boolean colon=s.charAt(j)==':';
            float cell=colon?sep:dx;
            float mid=start+cell/2;
            if(colon) {
                int color=decimal?GOLD:MINT;
                dot(c,mid,y-size*.123f,size*.034f,color); dot(c,mid,y+size*.125f,size*.034f,color);
            } else {
                p.setStyle(Paint.Style.FILL);p.setTextAlign(Paint.Align.CENTER);
                p.setColor(WHITE);p.setTypeface(NUM);p.setTextSize(size);p.setLetterSpacing(0);
                c.drawText(s,j,j+1,mid,y+size*.36f,p);
            }
            start+=cell;
        }
    }

    private void group(Canvas c,DecimalTime t, boolean decimal,float cx,float cy,float w,float h) {
        boolean analog=mode!=1, digits=mode!=2;
        float unit=Math.min(dp,Math.min(w/191,h/168));
        float title=Math.min(13*unit, w/15);
        float header=title*2.35f;
        float gap=Math.min(13*unit,h*.03f);
        float available=Math.max(1,h-header-gap);
        // Paired clocks share a baseline and a digit size even though their strings differ in length.
        float digitalH=digits ? (analog ? Math.min(available*.227f,w/(compare?4.46f:tenHours?2.82f:3.51f))
                :Math.min(available*.72f,w/(compare?4.32f:tenHours?2.57f:3.16f))) : 0;
        float face=analog ? Math.min(w*.96f,available-digitalH-(digits?gap:0)) : 0;
        float content=face+digitalH+header+gap+(digits&&analog?gap:0);
        float top=cy-content*.5f;
        String titleText=decimal?(cs?"DEKADICKÝ ČAS":"DECIMAL TIME"):(cs?"BĚŽNÝ ČAS":"STANDARD TIME");
        label(c,titleText,cx,top+header*.5f,title,decimal?GOLD:MINT,MED,.16f);
        top+=header+gap;
        if(analog) {
            dial(c,t,decimal,cx,top+face*.5f,face);
            top+=face+gap;
        }
        if(digits)digital(c,decimal?dec:regular,cx,top+digitalH*.5f,w*.96f,digitalH,decimal);
    }
    @Override protected void onDraw(Canvas c) {
        super.onDraw(c);
        float w=getWidth(),h=getHeight();
        if(w<=1||h<=1)return;
        p.setShader(background);p.setColor(0xffffffff);p.setStyle(Paint.Style.FILL);
        c.drawRect(0,0,w,h,p);p.setShader(null);
        long now=System.currentTimeMillis();
        DecimalTime t=preview>=0?DecimalTime.fromDayMillis(preview,tenHours):DecimalTime.at(now,tenHours);
        long dayStart=now-t.dayMillis;
        if(preview<0 && dayStart!=dateKey) {
            dateKey=dayStart; dateFormat.setTimeZone(TimeZone.getDefault());
            String str=dateFormat.format(new Date(now));date=Character.toUpperCase(str.charAt(0))+str.substring(1);
        }
        long nextKey=(t.dayMillis/1000)*10001+t.ticks;
        if(nextKey!=textKey) {
            textKey=nextKey;dec=t.decimalText();regular=t.standardText();
            String description=(cs?"Dekadický čas ":"Decimal time ")+dec+(cs?", běžný čas ":", standard time ")+regular;
            if(!description.contentEquals(getContentDescription()==null?"":getContentDescription()))setContentDescription(description);
        }
        boolean wide=w>h*1.03f;
        float margin=Math.min(w*.035f,20*dp);
        if(compare && wide){
            float side=w*.5f;
            line(c,side,h*.12f,side,h*.88f,dp,0xff23404b);
            group(c,t,true,side*.5f,h*.5f,side-2*margin,h*.96f);
            group(c,t,false,side*1.5f,h*.5f,side-2*margin,h*.96f);
        } else if(compare) {
            float half=h*.5f;
            line(c,w*.14f,half,w*.86f,half,dp,0xff26434d);
            group(c,t,true,w*.5f,half*.5f,w-2*margin,half*.94f);
            group(c,t,false,w*.5f,half*1.5f,w-2*margin,half*.94f);
        } else {
            float dh=h>360*dp?Math.min(h*.094f,55*dp):0;
            group(c,t,true,w*.5f,(h-dh)*.5f,w-2*margin,(h-dh)*.98f);
            if(dh>0) {
                String footer=preview>=0 ? (cs?"Náhled  ·  ":"Preview  ·  ")+regular : date;
                label(c,footer,w*.5f,h-dh*.47f,Math.min(15*dp,dh*.52f), MUTED,REG,.025f);
            }
        }
        removeCallbacks(tick);
        if(active && preview<0 && isShown()) {
            if(sweep && mode!=1)postInvalidateDelayed(30);
            else postDelayed(tick,Math.min(t.delayMillis(),1000-t.dayMillis%1000));
        }
    }
}
