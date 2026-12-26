package com.janeenglish.app;

import android.app.Activity;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.content.res.AssetFileDescriptor;
import android.media.MediaPlayer;
import org.json.*;
import java.io.*;
import java.util.Locale;

public class MainActivity extends Activity {
    static final int PAPER=0xfff8f7f1, INK=0xff183934, MUTED=0xff586d69, GREEN=0xff216356;
    static final int[] TINT={0xffd9efdf,0xfffbe3c6,0xffe0e5ff};
    static final int[] DARK={GREEN,0xff91441f,0xff39498a};
    static JSONArray books;
    int level=-1, unit=-1, lesson=-1, page, active=-1;
    int[] offsets=new int[3];
    LinearLayout root, list;
    ScrollView scroll;
    SurfaceView screen;
    MediaPlayer player;
    JSONArray lines;
    TextView[] buttons;
    boolean ready, waiting;
    Runnable stopAt;
    int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
    String number(int n){return String.format(Locale.US,"%02d",n+1);}
    LinearLayout box(boolean row){
        LinearLayout v=new LinearLayout(this);
        v.setOrientation(row?0:1);
        if(row)v.setGravity(Gravity.CENTER_VERTICAL);
        return v;
    }
    void pad(View v,int x,int y){v.setPadding(dp(x),dp(y),dp(x),dp(y));}
    GradientDrawable bg(int color,int radius){
        GradientDrawable d=new GradientDrawable();
        d.setColor(color); d.setCornerRadius(dp(radius)); return d;
    }
    TextView label(String text,int size,int color,boolean bold){
        TextView v=new TextView(this);
        v.setText(text);v.setTextSize(size);v.setTextColor(color);
        v.setTypeface(Typeface.create("sans-serif",bold?1:0));
        v.setGravity(Gravity.CENTER_VERTICAL);v.setLineSpacing(dp(2),1);
        return v;
    }
    void flex(LinearLayout row,View v){row.addView(v,new LinearLayout.LayoutParams(0,-2,1));}
    void gap(LinearLayout parent,int n){parent.addView(new Space(this),dp(n),dp(n));}
    void tap(View v,Runnable r){
        Drawable base=v.getBackground();
        v.setBackground(new RippleDrawable(android.content.res.ColorStateList.valueOf(0x22163930),base,bg(Color.WHITE,16)));
        v.setOnClickListener(x->r.run());
    }
    void add(View v){list.addView(v,-1,-2);gap(list,12);}
    TextView key(String s,Runnable r){
        TextView t=label(s,16,INK,true);t.setGravity(Gravity.CENTER);
        t.setMinHeight(dp(50));t.setBackground(bg(Color.WHITE,16));tap(t,r);return t;
    }
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        if(books==null)try(InputStream in=getAssets().open("books.json")){
            ByteArrayOutputStream bytes=new ByteArrayOutputStream();
            byte[] b=new byte[16384]; int n;
            while((n=in.read(b))!=-1)bytes.write(b,0,n);
            books=new JSONArray(bytes.toString("UTF-8"));
        }catch(Exception e){throw new IllegalStateException(e);}
        if(state!=null){
            level=state.getInt("l");unit=state.getInt("u");lesson=state.getInt("s");
            page=state.getInt("p"); offsets=state.getIntArray("y");
        }
        getWindow().setStatusBarColor(PAPER);getWindow().setNavigationBarColor(PAPER);
        getWindow().getDecorView().setSystemUiVisibility(0x2010);
        render();
    }
    @Override protected void onSaveInstanceState(Bundle b){
        super.onSaveInstanceState(b);remember();
        b.putInt("l",level);b.putInt("u",unit);b.putInt("s",lesson);b.putInt("p",page);b.putIntArray("y",offsets);
    }
    int depth(){return level<0?0:unit<0?1:lesson<0?2:3;}
    void remember(){if(depth()<3)offsets[depth()]=scroll.getScrollY();}
    void enter(int i){
        remember();
        if(level<0){level=i;offsets[1]=0;}
        else if(unit<0){unit=i;offsets[2]=0;}
        else{lesson=i;page=0;}
        render();
    }
    @Override public void onBackPressed(){
        if(lesson>=0)lesson=-1;
        else if(unit>=0)unit=-1;
        else if(level>=0)level=-1;
        else{finish();return;}
        render();
    }
    void render(){
        release();screen=null;
        root=box(false);root.setBackgroundColor(PAPER);
        root.setOnApplyWindowInsetsListener((v,w)->{
            if(android.os.Build.VERSION.SDK_INT>=35){
                Insets i=w.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
                v.setPadding(i.left,i.top,i.right,i.bottom);
            }
            return w;
        });
        setContentView(root);
        int margin=Math.max(20,(getResources().getConfiguration().screenWidthDp-600)/2);
        if(level>=0){
            LinearLayout bar=box(true);pad(bar,margin,10);
            TextView back=key("←",this::onBackPressed);back.setTextSize(25);back.setContentDescription("返回");
            bar.addView(back,dp(50),dp(50));gap(bar,14);
            String title=unit<0?"Level "+(level+1):lesson<0?currentUnit().optString("name"):sessions().optJSONObject(lesson).optString("name");
            flex(bar,label(title,21,INK,true));root.addView(bar);
        }
        scroll=new ScrollView(this);scroll.setVerticalScrollBarEnabled(false);
        root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        list=box(false);pad(list,margin,14);scroll.addView(list);
        if(level<0) home();
        else if(lesson<0){
            JSONArray data=unit<0?books.optJSONArray(level):sessions();
            add(label(unit<0?"全部单元   /   "+data.length():"Level "+(level+1)+"    /    单元 "+number(unit),14,MUTED,true));
            for(int i=0;i<data.length();i++)entry(i,data.optJSONObject(i));
        }else reader(margin);
        if(depth()<3){
            int y=offsets[depth()];ScrollView v=scroll;v.post(()->v.scrollTo(0,y));
        }
    }
    JSONObject currentUnit(){return books.optJSONArray(level).optJSONObject(unit);}
    JSONArray sessions(){return currentUnit().optJSONArray("sessions");}
    void home(){
        gap(list,22);
        LinearLayout logo=box(true);
        ImageView icon=new ImageView(this);icon.setImageResource(R.drawable.book);
        logo.addView(icon,dp(28),dp(28));gap(logo,10);
        logo.addView(label("Jane English",18,GREEN,true));add(logo);
        gap(list,12);add(label("选择课本",32,INK,true));gap(list,10);
        for(int i=0;i<books.length();i++){
            final int index=i;
            JSONArray units=books.optJSONArray(i);int count=0;
            for(int j=0;j<units.length();j++)count+=units.optJSONObject(j).optJSONArray("sessions").length();
            LinearLayout row=box(true);row.setBackground(bg(TINT[i],24));pad(row,18,20);
            View cover=new View(this){
                protected void onDraw(Canvas c){
                    Paint p=new Paint(1);p.setColor(DARK[index]);
                    c.scale(getWidth()/76f,getHeight()/98f);
                    c.drawRoundRect(0,0,76,98,7,7,p);
                    p.setColor(TINT[index]);p.setStrokeWidth(1);c.drawLine(7,0,7,98,p);
                    p.setTextSize(26);p.setFakeBoldText(true);c.drawText("L"+(index+1),17,37,p);
                    c.clipRect(9,44,76,98);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(4);
                    for(int r=10;r<=55;r+=9)c.drawCircle(60-index*13,105,r,p);
                }
            };
            row.addView(cover,dp(76),dp(98));gap(row,18);
            LinearLayout info=box(false);info.addView(label("Level "+(i+1),25,DARK[i],true));
            gap(info,6);info.addView(label(units.length()+" 单元  ·  "+count+" 节",14,DARK[i],false));
            flex(row,info);row.addView(label("›",30,DARK[i],false));
            tap(row,()->enter(index));add(row);
        }
    }
    void entry(int i,JSONObject item){
        LinearLayout row=box(true);pad(row,14,16);row.setBackground(bg(Color.WHITE,19));
        TextView id=label(number(i),16,DARK[level],true);id.setGravity(Gravity.CENTER);
        id.setBackground(bg(TINT[level],14));row.addView(id,dp(46),dp(46));gap(row,14);
        LinearLayout info=box(false);info.addView(label(item.optString("name"),18,INK,true));
        gap(info,3);
        String meta=unit<0?item.optJSONArray("sessions").length()+" 节":item.optString("label")+"  ·  "+item.optJSONArray("pages").length()+" 页";
        info.addView(label(meta,14,MUTED,false));flex(row,info);
        row.addView(label(" ›",24,MUTED,false));tap(row,()->enter(i));add(row);
    }
    ImageView picture(String name){
        ImageView v=new ImageView(this);
        try(InputStream in=getAssets().open(name)){
            Drawable d;
            if(name.endsWith(".gif") && android.os.Build.VERSION.SDK_INT>=28){
                d=ImageDecoder.decodeDrawable(ImageDecoder.createSource(getAssets(),name));
                if(d instanceof Animatable)((Animatable)d).start();
            }else d=Drawable.createFromStream(in,name);
            v.setImageDrawable(d);
        }catch(IOException e){throw new IllegalStateException(e);}
        v.setAdjustViewBounds(true);v.setScaleType(ImageView.ScaleType.FIT_CENTER);
        v.setMaxHeight(dp(260));v.setBackground(bg(Color.WHITE,18));v.setClipToOutline(true);return v;
    }
    void reader(int margin){
        JSONArray pages=sessions().optJSONObject(lesson).optJSONArray("pages");
        JSONObject item=pages.optJSONObject(page);
        lines=item.optJSONArray("rows");buttons=new TextView[lines.length()];
        LinearLayout progress=box(true);
        ProgressBar track=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
        track.setMax(pages.length());track.setProgress(page+1);
        track.setProgressTintList(android.content.res.ColorStateList.valueOf(GREEN));flex(progress,track);
        progress.addView(label("    "+(page+1)+" / "+pages.length(),14,MUTED,true));add(progress);
        JSONArray pics=item.optJSONArray("images");
        if(pics.length()>0){
            LinearLayout gallery=box(true);
            for(int i=0;i<pics.length();i++){
                if(i>0)gap(gallery,6);
                flex(gallery,picture(pics.optString(i)));
            }
            add(gallery);
        }
        if(lines.optJSONObject(0).optString("file").endsWith(".mp4")){
            screen=new SurfaceView(this);
            int w=dp(getResources().getConfiguration().screenWidthDp-2*margin);
            int h=w*9/16;
            if(getResources().getConfiguration().screenHeightDp>520 && h<dp(getResources().getConfiguration().screenHeightDp)*.46f){
                LinearLayout.LayoutParams video=new LinearLayout.LayoutParams(w,h);
                video.gravity=Gravity.CENTER_HORIZONTAL;
                root.addView(screen,1,video);
            }else{
                list.addView(screen,-1,h);gap(list,12);
            }
            screen.getHolder().addCallback(new SurfaceHolder.Callback(){
                public void surfaceCreated(SurfaceHolder h){
                    if(screen!=null && screen.getHolder()==h)play(0);
                }
                public void surfaceChanged(SurfaceHolder h,int f,int w,int y){}
                public void surfaceDestroyed(SurfaceHolder h){
                    if(screen!=null && screen.getHolder()==h)release();
                }
            });
            screen.setOnClickListener(v->play(active<0?0:active));
        }
        for(int i=0;i<lines.length();i++){
            JSONObject line=lines.optJSONObject(i);
            if(!line.has("file")){
                if(!line.optString("title").isEmpty())add(label(line.optString("title"),22,GREEN,true));
                if(!line.optString("text").isEmpty())note(line.optString("text"));
                continue;
            }
            LinearLayout row=box(true);pad(row,12,16);row.setBackground(bg(Color.WHITE,18));
            if(!line.optString("avatar").isEmpty()){
                row.addView(picture(line.optString("avatar")),dp(36),dp(36));gap(row,8);
            }
            TextView b=label("▶",16,GREEN,true);b.setGravity(Gravity.CENTER);buttons[i]=b;
            b.setBackground(bg(TINT[0],24));row.addView(b,dp(44),dp(44));gap(row,12);
            flex(row,label(line.optString("text"),lines.length()==1?24:18,INK,true));
            final int index=i;tap(row,()->play(index));add(row);
        }
        if(!item.optString("note").isEmpty())note(item.optString("note"));
        LinearLayout nav=box(true);pad(nav,margin,12);
        TextView prev=key("上一页",()->{page--;render();});
        if(page==0){prev.setEnabled(false);prev.setAlpha(.4f);}
        flex(nav,prev);gap(nav,12);
        boolean last=page+1==pages.length(),done=lesson+1==sessions().length();
        TextView next=key(!last?"下一页":done?"返回目录":"下一课",()->{
            if(!last)page++;
            else if(done){onBackPressed();return;}
            else{lesson++;page=0;}
            render();
        });
        next.setTextColor(Color.WHITE);next.setBackground(bg(GREEN,16));flex(nav,next);root.addView(nav);
        if(screen==null && buttons[0]!=null)play(0);
    }
    void note(String text){
        TextView v=label(text,17,INK,false);v.setLineSpacing(dp(6),1);
        pad(v,18,18);v.setBackground(bg(TINT[level],18));add(v);
    }
    void release(){
        if(stopAt!=null){root.removeCallbacks(stopAt);stopAt=null;}
        if(player!=null){player.release();player=null;}
        if(active>=0)buttons[active].setText("▶");
        if(root!=null)root.setKeepScreenOn(false);
        active=-1;ready=false;waiting=false;
    }
    void play(int i){
        if(active==i){
            if(!ready)return;
            if(player.isPlaying()){
                player.pause();buttons[i].setText("▶");root.setKeepScreenOn(false);
            }else resumeLine();
            return;
        }
        release();active=i;
        JSONObject line=lines.optJSONObject(i);
        MediaPlayer mp=new MediaPlayer();player=mp;
        buttons[i].setText("…");
        try(AssetFileDescriptor fd=getAssets().openFd(line.optString("file"))){
            mp.setDataSource(fd.getFileDescriptor(),fd.getStartOffset(),fd.getLength());
            if(screen!=null)mp.setDisplay(screen.getHolder());
            mp.setOnErrorListener((p,a,b)->{if(player==p)failed();return true;});
            mp.setOnCompletionListener(p->{if(player==p)completeLine();});
            mp.setOnSeekCompleteListener(p->{if(player==p && waiting){waiting=false;resumeLine();}});
            mp.setOnPreparedListener(p->{
                if(player!=p)return;
                if(screen!=null && p.getVideoWidth()>0){
                    ViewGroup.LayoutParams lp=screen.getLayoutParams();
                    int width=scroll.getWidth()-list.getPaddingLeft()-list.getPaddingRight();
                    int height=width*p.getVideoHeight()/p.getVideoWidth();
                    if(screen.getParent()==root){
                        height=Math.min(height,dp(getResources().getConfiguration().screenHeightDp)*4/10);
                        lp.width=height*p.getVideoWidth()/p.getVideoHeight();
                    }
                    lp.height=height;
                    screen.setLayoutParams(lp);
                }
                if(line.optInt("start")>0){
                    waiting=true;p.seekTo(line.optInt("start"),MediaPlayer.SEEK_CLOSEST);
                }else resumeLine();
            });
            mp.prepareAsync();
        }catch(Exception e){failed();}
    }
    void resumeLine(){
        ready=true;player.start();buttons[active].setText("Ⅱ");root.setKeepScreenOn(true);
        int end=lines.optJSONObject(active).optInt("end");
        if(end>0 && stopAt==null){
            stopAt=new Runnable(){
                public void run(){
                    if(player==null)return;
                    if(player.getCurrentPosition()>=end)completeLine();
                    else root.postDelayed(this,40);
                }
            };
            root.postDelayed(stopAt,40);
        }
    }
    void completeLine(){
        int next=active+1;
        release();
        if(screen==null && next<lines.length()){
            View row=(View)buttons[next].getParent();
            if(row.getBottom()>scroll.getScrollY()+scroll.getHeight())
                scroll.smoothScrollTo(0,row.getTop()-dp(16));
            play(next);
        }
    }
    void failed(){
        release();Toast.makeText(this,"无法播放，请点按重试",Toast.LENGTH_SHORT).show();
    }
    @Override protected void onPause(){release();super.onPause();}
}
