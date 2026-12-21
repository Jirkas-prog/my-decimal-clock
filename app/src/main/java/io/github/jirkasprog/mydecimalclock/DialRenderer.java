package io.github.jirkasprog.mydecimalclock;

import android.graphics.*;

/** Shared artwork and hand positions for the activity and both analog widgets. */
final class DialRenderer {
    private static DialRenderer widgetRenderer;
    private final boolean halfDay, tenHours;
    private static final int GOLD = 0xffffb95b, MINT = 0xff61e5d2, WHITE = 0xfff3f5ef;
    private static final Typeface MED = Typeface.create("sans-serif-medium", Typeface.NORMAL);
    private static final Typeface REG = Typeface.create("sans-serif", Typeface.NORMAL);
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
    private final RectF rect = new RectF();
    private final Bitmap[] plates = new Bitmap[2];
    private final Paint image = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);

    DialRenderer(boolean tenHours, boolean halfDay) {
        this.tenHours=tenHours;
        this.halfDay=halfDay;
    }

    // Widget updates are serialized on the main thread. Reuse just the two static faces.
    static Bitmap widget(DecimalTime time, boolean decimal, boolean halfDay, int px) {
        if(widgetRenderer==null || widgetRenderer.tenHours!=time.tenHours || widgetRenderer.halfDay!=halfDay)
            widgetRenderer=new DialRenderer(time.tenHours,halfDay);
        Bitmap frame=Bitmap.createBitmap(px,px,Bitmap.Config.ARGB_8888);
        widgetRenderer.draw(new Canvas(frame),time,decimal,px*.5f,px*.5f,px,false);
        return frame;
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

    // Only the hands and the elapsed arc move. Keep the etched ticks and labels off the hot path.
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
        int n=decimal?(halfDay?50:100):60;
        int count=decimal?(tenHours && halfDay?5:10):12;
        int group=n/count;
        for(int i=0;i<n;i++) {
            boolean major=i%group==0, middle=decimal && group==10 && i%10==5;
            c.save();c.rotate(i*360f/n);
            line(c,0,-177,0,major?-161:middle?-166:-171,major?3.4f:middle?2.35f:1.55f,
                major?theme:middle?0xff8199a2:0xff536f7d);
            c.restore();
        }
        for(int i=0;i<count;i++) {
            double a=2*Math.PI*i/count;
            float x=(float)Math.sin(a),y=-(float)Math.cos(a);
            int hour=decimal?(tenHours?i:i*group):(i==0?12:i);
            String h=decimal && !tenHours && hour<10?"0"+hour:Integer.toString(hour);
            label(c,h,x*141,y*141,decimal?24:26,WHITE,MED,0);
        }
        ring(c,114,.9f,0xff2b4854);
        int inner=decimal?10:12;
        for(int i=0;i<inner;i++) {
            double a=2*Math.PI*i/inner;
            float x=(float)Math.sin(a),y=-(float)Math.cos(a);
            dot(c,x*114,y*114,1.95f,0xff557380);
            // On a ten-hour dial all three hands share one scale.
            if(decimal && tenHours && !halfDay)continue;
            label(c,decimal?Integer.toString(i):Integer.toString(i*5),x*97,y*97,15.2f,
                    decimal?0xff81cfc8:0xff9eb8c5,REG,0);
        }
        plates[which]=b;
        return b;
    }
    void draw(Canvas c, DecimalTime t, boolean decimal,float x,float y,float diameter,boolean sweep) {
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
            double turn=t.handTurns(decimal,hand,halfDay);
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

}
