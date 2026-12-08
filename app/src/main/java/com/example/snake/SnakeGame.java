package com.example.snake;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

public final class SnakeGame {
    public static final int SIZE = 20;
    public enum Direction {
        UP(0,-1), DOWN(0,1), LEFT(-1,0), RIGHT(1,0);
        public final int dx, dy;
        Direction(int dx,int dy) { this.dx=dx; this.dy=dy; }
        boolean opposite(Direction other) { return dx == -other.dx && dy == -other.dy; }
    }
    public enum State { READY, RUNNING, PAUSED, WALL_COLLISION, SELF_COLLISION, WON }
    private final Random random;
    private final ArrayDeque<Integer> snake = new ArrayDeque<>();
    private Direction direction, pending;
    private State state;
    private int food, score;

    public SnakeGame(Random random) { this.random = random; reset(); }
    public void reset() {
        snake.clear();
        snake.addLast(10*SIZE+7);
        snake.addLast(10*SIZE+6);
        snake.addLast(10*SIZE+5);
        direction=Direction.RIGHT;
        pending=null;
        score=0;
        food=10*SIZE+9;
        state=State.READY;
    }
    public State state() { return state; }
    public int score() { return score; }
    public int length() { return snake.size(); }
    public int food() { return food; }
    public int head() { return snake.peekFirst(); }
    public Direction direction() { return direction; }
    public List<Integer> body() {
        return Collections.unmodifiableList(new ArrayList<>(snake));
    }
    public void start() {
        if (state==State.READY || state==State.PAUSED) state=State.RUNNING;
    }
    public void pause() {
        if (state==State.RUNNING) { state=State.PAUSED; pending=null; }
    }
    public void turn(Direction next) {
        if (state!=State.RUNNING || pending!=null || next==direction || next.opposite(direction)) return;
        pending=next;
    }
    public void tick() {
        if (state!=State.RUNNING) return;
        if (pending!=null) { direction=pending; pending=null; }
        int head=head();
        int x=head%SIZE+direction.dx, y=head/SIZE+direction.dy;
        if (x<0 || x>=SIZE || y<0 || y>=SIZE) {
            state=State.WALL_COLLISION; return;
        }
        int next=y*SIZE+x;
        boolean grows=next==food;
        // The tail vacates its previous cell on a non-growing move.
        if (snake.contains(next) && (grows || next!=snake.peekLast())) {
            state=State.SELF_COLLISION; return;
        }
        snake.addFirst(next);
        if (grows) {
            score++;
            ArrayList<Integer> free=new ArrayList<>();
            for(int p=0;p<SIZE*SIZE;p++) if(!snake.contains(p)) free.add(p);
            if(free.isEmpty()) { food=-1; state=State.WON; }
            else food=free.get(random.nextInt(free.size()));
        } else {
            snake.removeLast();
        }
    }
}
