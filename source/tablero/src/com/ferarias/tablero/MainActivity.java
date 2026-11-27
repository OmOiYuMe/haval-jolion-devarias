package com.ferarias.tablero;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Context;
import android.content.ServiceConnection;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.lang.reflect.Method;

/** Tablero byferarias — relojes (gauges) con los nombres reales del CarSensorManager. */
public class MainActivity extends Activity {

    // RELOJES:  tipo, etiqueta, unidad, modo, min, max, colorHex, warn(abs), crit(abs)
    static final Object[][] GAUGES = {
        {2,  "Velocidad",   "km/h", "spd", 0f,   200f, "#39d98a", null,  null},
        {3,  "RPM",         "rpm",  "f0i", 0f,   7000f,"#58a0ff", 5500f, 6500f},
        {15, "Agua",        "°C","f0i",40f,  120f, "#39d98a", 105f,  112f},  // ENGINE_COOLANT_TEMP
        {16, "Aceite",      "°C","f0i",40f,  150f, "#39d98a", 125f,  140f},  // ENGINE_OIL_TEMP
        {5,  "Nafta",       "%",    "f0i", 0f,   100f, "#ffb454", null,  null},   // FUEL_LEVEL
    };
    // DATOS (cards): tipo, etiqueta, unidad, modo
    static final Object[][] STATS = {
        {4,  "Odómetro",  "km",   "f0i"},
        {12, "Ambiente",       "°C","f0"},
        {12, "Presión",   "kPa",  "f1"},
        {13, "Marcha",         "",     "i0"},
        {22, "Encendido",      "",     "i0"},
    };
    // CHIPS (estado on/off): tipo, etiqueta
    static final Object[][] CHIPS = {
        {6,  "Freno mano"}, {8, "Nafta baja"}, {9, "Noche"}, {24, "ABS"}, {25, "Tracción"},
    };

    private Object sensorMgr; private Class<?> carCls; private Object car; private Method mGetLatest;
    private final GaugeView[] gv = new GaugeView[GAUGES.length];
    private final TextView[] sv = new TextView[STATS.length];
    private final TextView[] cv = new TextView[CHIPS.length];
    private TextView status;
    private final Handler handler = new Handler();

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        float d = getResources().getDisplayMetrics().density;
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Color.parseColor("#0b0e13"));
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = (int)(16*d);
        root.setPadding(pad, (int)(14*d), pad, (int)(16*d));
        scroll.addView(root);

        LinearLayout head = new LinearLayout(this); head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = new TextView(this); title.setText("TABLERO");
        title.setTextColor(Color.WHITE); title.setTextSize(22); title.setLetterSpacing(0.16f);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, -2, 1f); title.setLayoutParams(tlp);
        head.addView(title);
        status = new TextView(this); status.setTextColor(Color.parseColor("#7e8a9a")); status.setTextSize(12);
        head.addView(status);
        root.addView(head);

        // Fila de relojes
        LinearLayout row = new LinearLayout(this); row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, (int)(12*d), 0, (int)(6*d));
        for (int i = 0; i < GAUGES.length; i++) {
            Object[] g = GAUGES[i];
            GaugeView gauge = new GaugeView(this, (String)g[1], (String)g[2], (Float)g[4], (Float)g[5],
                Color.parseColor((String)g[6]), (Float)g[7], (Float)g[8]);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
            lp.setMargins((int)(6*d),0,(int)(6*d),0); gauge.setLayoutParams(lp);
            gv[i] = gauge; row.addView(gauge);
        }
        root.addView(row);

        // Fila de datos
        LinearLayout srow = new LinearLayout(this); srow.setOrientation(LinearLayout.HORIZONTAL);
        srow.setPadding(0, (int)(10*d), 0, 0);
        for (int i = 0; i < STATS.length; i++) {
            LinearLayout card = new LinearLayout(this); card.setOrientation(LinearLayout.VERTICAL);
            card.setBackgroundColor(Color.parseColor("#141a22"));
            card.setPadding((int)(14*d),(int)(12*d),(int)(14*d),(int)(12*d));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,-2,1f); lp.setMargins((int)(6*d),0,(int)(6*d),0);
            card.setLayoutParams(lp);
            TextView l = new TextView(this); l.setText((String)STATS[i][1]); l.setTextColor(Color.parseColor("#7e8a9a")); l.setTextSize(12);
            TextView v = new TextView(this); v.setText("—"); v.setTextColor(Color.parseColor("#cfe8d8")); v.setTextSize(22);
            TextView u = new TextView(this); u.setText((String)STATS[i][2]); u.setTextColor(Color.parseColor("#56657a")); u.setTextSize(11);
            card.addView(l); card.addView(v); card.addView(u);
            sv[i] = v; srow.addView(card);
        }
        root.addView(srow);

        // Fila de chips
        LinearLayout crow = new LinearLayout(this); crow.setOrientation(LinearLayout.HORIZONTAL);
        crow.setPadding(0,(int)(12*d),0,0);
        for (int i = 0; i < CHIPS.length; i++) {
            TextView chip = new TextView(this);
            chip.setText((String)CHIPS[i][1]); chip.setTextSize(13); chip.setGravity(Gravity.CENTER);
            chip.setPadding((int)(12*d),(int)(8*d),(int)(12*d),(int)(8*d));
            chip.setBackgroundColor(Color.parseColor("#141a22")); chip.setTextColor(Color.parseColor("#56657a"));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,-2,1f); lp.setMargins((int)(6*d),0,(int)(6*d),0);
            chip.setLayoutParams(lp); cv[i] = chip; crow.addView(chip);
        }
        root.addView(crow);

        TextView credit = new TextView(this); credit.setText("dev byferarias");
        credit.setTextColor(Color.parseColor("#3a4556")); credit.setTextSize(13);
        credit.setPadding(0,(int)(18*d),0,0); credit.setGravity(Gravity.CENTER);
        root.addView(credit);

        setContentView(scroll);
        connectCar();
    }

    private void connectCar() {
        try {
            carCls = Class.forName("android.car.Car");
            ServiceConnection conn = new ServiceConnection() {
                public void onServiceConnected(ComponentName n, IBinder s) { onCarReady(); }
                public void onServiceDisconnected(ComponentName n) { }
            };
            Method create = null;
            for (Method m : carCls.getMethods()) {
                Class<?>[] p = m.getParameterTypes();
                if (m.getName().equals("createCar") && p.length>=2 && p[0]==Context.class && ServiceConnection.class.isAssignableFrom(p[1])) { create=m; break; }
            }
            car = (create.getParameterTypes().length==2) ? create.invoke(null,this,conn) : create.invoke(null,this,conn,null);
            carCls.getMethod("connect").invoke(car);
        } catch (Throwable t) { status.setText("ERROR"); }
    }

    private void onCarReady() {
        try {
            sensorMgr = carCls.getMethod("getCarManager", String.class).invoke(car, "sensor");
            Class<?> sm = sensorMgr.getClass();
            mGetLatest = sm.getMethod("getLatestSensorEvent", int.class);
            Class<?> lc = Class.forName("android.car.hardware.CarSensorManager$OnSensorChangedListener");
            Object listener = java.lang.reflect.Proxy.newProxyInstance(lc.getClassLoader(), new Class[]{lc}, (p,m,a)->null);
            Method reg = null;
            for (Method m : sm.getMethods()) if (m.getName().equals("registerListener") && m.getParameterTypes().length>=3) { reg=m; break; }
            int[] all = {2,3,15,16,5,4,12,13,22,6,8,9,24,25};
            for (int t : all) { try { if (reg!=null) reg.invoke(sensorMgr, listener, t, 1); } catch (Throwable ig) {} }
            status.setText("en vivo"); handler.post(refresh);
        } catch (Throwable t) { status.setText("ERROR mgr"); }
    }

    private float readFloat(int type, String mode) {
        try {
            Object ev = mGetLatest.invoke(sensorMgr, type);
            if (ev == null) return Float.NaN;
            float[] fv = (float[]) ev.getClass().getField("floatValues").get(ev);
            int[] iv = (int[]) ev.getClass().getField("intValues").get(ev);
            switch (mode) {
                case "spd": return fv[0]*3.6f;
                case "f0": case "f0i": return fv[0];
                case "f1": return fv.length>1 ? fv[1] : Float.NaN;
                case "i0": return iv[0];
                case "bool": return iv[0];
            }
        } catch (Throwable t) {}
        return Float.NaN;
    }

    private final Runnable refresh = new Runnable() {
        public void run() {
            for (int i=0;i<GAUGES.length;i++) gv[i].setValue(readFloat((Integer)GAUGES[i][0], (String)GAUGES[i][3]));
            for (int i=0;i<STATS.length;i++) {
                float v = readFloat((Integer)STATS[i][0], (String)STATS[i][3]);
                String mode=(String)STATS[i][3];
                sv[i].setText(Float.isNaN(v) ? "—" : (mode.equals("f0")?String.format("%.1f",v):String.valueOf(Math.round(v))));
            }
            for (int i=0;i<CHIPS.length;i++) {
                float v = readFloat((Integer)CHIPS[i][0], "bool");
                boolean on = !Float.isNaN(v) && v!=0;
                cv[i].setTextColor(Color.parseColor(on ? "#ffb454" : "#56657a"));
                cv[i].setBackgroundColor(Color.parseColor(on ? "#2a2112" : "#141a22"));
            }
            handler.postDelayed(this, 700);
        }
    };

    @Override protected void onDestroy() {
        super.onDestroy();
        handler.removeCallbacks(refresh);
        try { if (car!=null) carCls.getMethod("disconnect").invoke(car); } catch (Throwable ig) {}
    }

    // ---- Reloj circular ----
    static class GaugeView extends View {
        final String label, unit; final float min, max; final int base; final Float warn, crit;
        float value = Float.NaN;
        final Paint pTrack, pArc, pVal, pLbl, pUnit;
        GaugeView(Context c, String label, String unit, float min, float max, int base, Float warn, Float crit) {
            super(c); this.label=label; this.unit=unit; this.min=min; this.max=max; this.base=base; this.warn=warn; this.crit=crit;
            pTrack=new Paint(Paint.ANTI_ALIAS_FLAG); pTrack.setStyle(Paint.Style.STROKE); pTrack.setStrokeCap(Paint.Cap.ROUND); pTrack.setColor(Color.parseColor("#1e2730"));
            pArc=new Paint(Paint.ANTI_ALIAS_FLAG); pArc.setStyle(Paint.Style.STROKE); pArc.setStrokeCap(Paint.Cap.ROUND);
            pVal=new Paint(Paint.ANTI_ALIAS_FLAG); pVal.setColor(Color.WHITE); pVal.setTextAlign(Paint.Align.CENTER); pVal.setFakeBoldText(true);
            pLbl=new Paint(Paint.ANTI_ALIAS_FLAG); pLbl.setColor(Color.parseColor("#8a97a7")); pLbl.setTextAlign(Paint.Align.CENTER);
            pUnit=new Paint(Paint.ANTI_ALIAS_FLAG); pUnit.setColor(Color.parseColor("#56657a")); pUnit.setTextAlign(Paint.Align.CENTER);
        }
        void setValue(float v){ value=v; invalidate(); }
        int color(){ if(!Float.isNaN(value)){ if(crit!=null && value>=crit) return Color.parseColor("#f0736f"); if(warn!=null && value>=warn) return Color.parseColor("#ffb454"); } return base; }
        @Override protected void onMeasure(int wm, int hm){ int s=MeasureSpec.getSize(wm); if(s<=0)s=240; setMeasuredDimension(s, s); }
        @Override protected void onDraw(Canvas c){
            int w=getWidth(), h=getHeight(); float sw=w*0.08f; float r=Math.min(w,h)/2f - sw; float cx=w/2f, cy=h/2f;
            RectF rect=new RectF(cx-r,cy-r,cx+r,cy+r); float start=135, sweep=270;
            pTrack.setStrokeWidth(sw); pArc.setStrokeWidth(sw);
            c.drawArc(rect,start,sweep,false,pTrack);
            if(!Float.isNaN(value)){ float f=Math.max(0,Math.min(1,(value-min)/(max-min))); pArc.setColor(color()); c.drawArc(rect,start,sweep*f,false,pArc); }
            pVal.setTextSize(r*0.62f); pLbl.setTextSize(r*0.26f); pUnit.setTextSize(r*0.24f);
            String vs = Float.isNaN(value) ? "—" : String.valueOf(Math.round(value));
            c.drawText(label, cx, cy - r*0.52f, pLbl);
            c.drawText(vs, cx, cy + r*0.22f, pVal);
            c.drawText(unit, cx, cy + r*0.58f, pUnit);
        }
    }
}
