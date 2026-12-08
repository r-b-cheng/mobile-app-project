package com.example.snake;

import android.app.Activity;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.List;
import java.util.Random;

public final class MainActivity extends Activity {
    private static final int BG=0xFFF5F5EE, INK=0xFF142A23, MUTED=0xFF53665C;
    private static final int DARK=0xFF152F28, GRID=0xFF284239;
    private static final int GREEN=0xFF92D66F, HEAD=0xFFD8F5A8, FOOD=0xFFFFA06A;
    private static final long TICK_MS=500;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final SnakeGame game=new SnakeGame(new Random());
    private TextView score,length,best,status;
    private Button start;
    private BoardView board;
    private SharedPreferences preferences;
    private int highScore;
    private final Runnable clock=new Runnable() {
        @Override public void run() {
            game.tick();
            render();
            if(game.state()==SnakeGame.State.RUNNING) handler.postDelayed(this,TICK_MS);
        }
    };
    private int dp(float n) { return Math.round(n*getResources().getDisplayMetrics().density); }
    private GradientDrawable round(int color,int radius) {
        GradientDrawable d=new GradientDrawable(); d.setColor(color); d.setCornerRadius(dp(radius)); return d;
    }
    private TextView text(String value,int size,int color,boolean bold) {
        TextView t=new TextView(this); t.setText(value); t.setTextSize(size); t.setTextColor(color);
        if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);
        return t;
    }
    private LinearLayout vertical() {
        LinearLayout l=new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); return l;
    }
    private LinearLayout row() {
        LinearLayout l=new LinearLayout(this); l.setOrientation(LinearLayout.HORIZONTAL); l.setGravity(Gravity.CENTER_VERTICAL); return l;
    }
    private Button button(String label,int color,int textColor, View.OnClickListener listener) {
        Button b=new Button(this); b.setText(label); b.setAllCaps(false); b.setTextSize(15);
        b.setTextColor(textColor); b.setTypeface(Typeface.DEFAULT,Typeface.BOLD);
        b.setMinHeight(0); b.setMinimumHeight(0); b.setMinWidth(0); b.setMinimumWidth(0);
        b.setPadding(dp(8),0,dp(8),0); b.setBackground(round(color,10));
        b.setOnClickListener(listener); return b;
    }
    private void addWeighted(LinearLayout line,View v,int height) {
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(height),1);
        p.setMargins(dp(3),0,dp(3),0); line.addView(v,p);
    }
    private void addGap(LinearLayout root,int h) { root.addView(new View(this),new LinearLayout.LayoutParams(1,dp(h))); }
    @Override public void onCreate(Bundle saved) {
        super.onCreate(saved);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        preferences=getSharedPreferences("snake",MODE_PRIVATE);
        highScore=preferences.getInt("best",0);
        LinearLayout root=vertical();
        root.setPadding(dp(16),dp(12),dp(16),dp(12)); root.setBackgroundColor(BG);
        TextView kicker=text("CLASSIC ARCADE",11,MUTED,true); kicker.setLetterSpacing(.14f); root.addView(kicker);
        root.addView(text("Snake",34,INK,true));
        addGap(root,8);
        LinearLayout metrics=row();
        score=text("Score: 0",17,INK,true);
        length=text("Length: 3",15,INK,false);
        best=text("Best: 0",15,INK,false);
        for(TextView t:new TextView[]{score,length,best}) {
            t.setGravity(Gravity.CENTER); t.setPadding(dp(5),dp(8),dp(5),dp(8));
            t.setBackground(round(0xFFE5EBDD,9)); addWeighted(metrics,t,38);
        }
        root.addView(metrics);
        addGap(root,10);
        board=new BoardView();
        root.addView(board,new LinearLayout.LayoutParams(-1,0,1f));
        addGap(root,8);
        status=text("",19,INK,true); status.setGravity(Gravity.CENTER);
        root.addView(status);
        TextView help=text("Tap arrows or swipe the board. Eat food to grow. Avoid walls and your own body.",13,MUTED,false);
        help.setGravity(Gravity.CENTER); help.setPadding(dp(4),dp(4),dp(4),dp(5)); root.addView(help);
        LinearLayout directions=row();
        addWeighted(directions,button("Left",0xFFDDE7D8,INK,v->game.turn(SnakeGame.Direction.LEFT)),48);
        addWeighted(directions,button("Up",0xFFDDE7D8,INK,v->game.turn(SnakeGame.Direction.UP)),48);
        addWeighted(directions,button("Down",0xFFDDE7D8,INK,v->game.turn(SnakeGame.Direction.DOWN)),48);
        addWeighted(directions,button("Right",0xFFDDE7D8,INK,v->game.turn(SnakeGame.Direction.RIGHT)),48);
        root.addView(directions);
        addGap(root,8);
        LinearLayout actions=row();
        start=button("Start",DARK,Color.WHITE,v->toggle());
        addWeighted(actions,start,48);
        addWeighted(actions,button("Restart",0xFFDDE7D8,INK,v->reset()),48);
        root.addView(actions);
        setContentView(root);
        render();
    }
    private void reset() {
        handler.removeCallbacks(clock); game.reset(); render();
    }
    private void toggle() {
        switch(game.state()) {
            case RUNNING: handler.removeCallbacks(clock); game.pause(); break;
            case READY: case PAUSED: game.start(); handler.removeCallbacks(clock); handler.postDelayed(clock,TICK_MS); break;
            default: game.reset(); game.start(); handler.removeCallbacks(clock); handler.postDelayed(clock,TICK_MS); break;
        }
        render();
    }
    private void render() {
        if(game.score()>highScore) {
            highScore=game.score(); preferences.edit().putInt("best",highScore).apply();
        }
        score.setText("Score: "+game.score());
        length.setText("Length: "+game.length());
        best.setText("Best: "+highScore);
        switch(game.state()) {
            case READY: status.setText("Ready to play"); start.setText("Start"); break;
            case RUNNING: status.setText("Playing"); start.setText("Pause"); break;
            case PAUSED: status.setText("Paused"); start.setText("Resume"); break;
            case WALL_COLLISION: status.setText("Game over - Wall collision"); start.setText("Play again"); break;
            case SELF_COLLISION: status.setText("Game over - Self collision"); start.setText("Play again"); break;
            case WON: status.setText("Board cleared!"); start.setText("Play again"); break;
        }
        board.setContentDescription("Game board. Head: "+(game.head()%SnakeGame.SIZE)+","+(game.head()/SnakeGame.SIZE)+". Length: "+game.length()+".");
        board.invalidate();
    }
    @Override protected void onPause() {
        super.onPause();
        if(game.state()==SnakeGame.State.RUNNING) { handler.removeCallbacks(clock); game.pause(); render(); }
    }
    @Override protected void onDestroy() {
        handler.removeCallbacks(clock);
        super.onDestroy();
    }
    private final class BoardView extends View {
        private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        private float touchX,touchY;
        BoardView(){ super(MainActivity.this); setFocusable(true); setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES); }
        private void fill(Canvas c,RectF r,float rad,int color){
            paint.setColor(color); c.drawRoundRect(r,rad,rad,paint);
        }
        @Override protected void onDraw(Canvas c) {
            super.onDraw(c);
            float side=Math.min(getWidth(),getHeight());
            float left=(getWidth()-side)/2f, top=(getHeight()-side)/2f;
            float margin=dp(8);
            fill(c,new RectF(left,top,left+side,top+side),dp(12),DARK);
            float inner=Math.max(1,side-2*margin), cell=inner/SnakeGame.SIZE;
            float x0=left+margin,y0=top+margin;
            paint.setColor(GRID); paint.setStrokeWidth(.8f);
            for(int i=0;i<=SnakeGame.SIZE;i++){
                float x=x0+i*cell,y=y0+i*cell;
                c.drawLine(x,y0,x,y0+inner,paint); c.drawLine(x0,y,x0+inner,y,paint);
            }
            if(game.food()>=0) {
                int p=game.food();
                paint.setColor(FOOD);
                c.drawCircle(x0+(p%SnakeGame.SIZE+.5f)*cell,y0+(p/SnakeGame.SIZE+.5f)*cell,cell*.36f,paint);
            }
            List<Integer> body=game.body();
            for(int i=body.size()-1;i>=0;i--) {
                int p=body.get(i);
                float x=x0+(p%SnakeGame.SIZE)*cell,y=y0+(p/SnakeGame.SIZE)*cell;
                float inset=cell*.08f;
                fill(c,new RectF(x+inset,y+inset,x+cell-inset,y+cell-inset),cell*.22f,i==0?HEAD:GREEN);
                if(i==0){
                    paint.setColor(DARK);
                    SnakeGame.Direction d=game.direction();
                    float cx=x+cell*.5f+d.dx*cell*.19f,cy=y+cell*.5f+d.dy*cell*.19f;
                    c.drawCircle(cx-d.dy*cell*.16f,cy+d.dx*cell*.16f,cell*.065f,paint);
                    c.drawCircle(cx+d.dy*cell*.16f,cy-d.dx*cell*.16f,cell*.065f,paint);
                }
            }
        }
        @Override public boolean onTouchEvent(MotionEvent e) {
            if(e.getAction()==MotionEvent.ACTION_DOWN){ touchX=e.getX();touchY=e.getY(); return true; }
            if(e.getAction()==MotionEvent.ACTION_UP){
                float dx=e.getX()-touchX,dy=e.getY()-touchY;
                if(Math.max(Math.abs(dx),Math.abs(dy))>=dp(20)){
                    if(Math.abs(dx)>Math.abs(dy))game.turn(dx>0?SnakeGame.Direction.RIGHT:SnakeGame.Direction.LEFT);
                    else game.turn(dy>0?SnakeGame.Direction.DOWN:SnakeGame.Direction.UP);
                } else performClick();
                return true;
            }
            return true;
        }
        @Override public boolean performClick(){ super.performClick(); return true; }
    }
}
