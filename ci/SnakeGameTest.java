package com.example.snake;

import java.util.Random;

public final class SnakeGameTest {
    static void check(boolean condition,String message) {
        if(!condition) throw new AssertionError(message);
    }
    public static void main(String[] args) {
        SnakeGame g=new SnakeGame(new Random(42));
        check(g.state()==SnakeGame.State.READY && g.length()==3 && g.score()==0,"Initial state");
        g.start(); g.turn(SnakeGame.Direction.LEFT); g.tick();
        check(g.head()%SnakeGame.SIZE==8,"Immediate reverse must be ignored");
        g.tick();
        check(g.length()==4 && g.score()==1 && !g.body().contains(g.food()),"Food grows snake and spawns off body");
        int head=g.head(); g.pause(); g.tick();
        check(g.head()==head && g.state()==SnakeGame.State.PAUSED,"Pause freezes game");
        g.start();
        for(int i=0;i<SnakeGame.SIZE;i++)g.tick();
        check(g.state()==SnakeGame.State.WALL_COLLISION,"Wall collision ends game");
        g.reset();
        check(g.length()==3 && g.score()==0 && g.state()==SnakeGame.State.READY,"Restart resets state");
        System.out.println("PASS: initial state, reversal, food growth, food placement, pause, wall collision, restart");

        // Select two free cells immediately above and to the left of the first food.
        SnakeGame s=new SnakeGame(new Random(){
            int calls=0;
            @Override public int nextInt(int bound){ return (calls++==0?189:calls==2?188:0)%bound; }
        });
        s.start();s.tick();s.tick(); // first food (9,10)
        s.turn(SnakeGame.Direction.UP);s.tick(); // (9,9)
        s.turn(SnakeGame.Direction.LEFT);s.tick(); // (8,9)
        check(s.length()==6 && s.score()==3,"Setup for self collision via normal moves");
        s.turn(SnakeGame.Direction.DOWN);s.tick(); // into occupied non-tail cell (8,10)
        check(s.state()==SnakeGame.State.SELF_COLLISION,"Self collision must end game");
        System.out.println("PASS: self collision through a valid sequence of moves");
    }
}
