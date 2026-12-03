package com.mdibrahim.maabar;

import java.util.ArrayList;
import java.util.ArrayDeque;

/** one river-crossing puzzle: the items, the boat, and the rules that forbid a bank layout */
public class Puzzle {
    public final String title, rule;
    public final int cap, rower;
    public final int n;
    public final String[] names;
    public final String[] kinds;
    public final int[] variants;
    public final int[][] pairs;   // {a, b, guard}: a and b may not share a bank unless guard is there too
    public final int[] groups;    // guards/thieves counting rule: group 0 must never be outnumbered

    public Puzzle(String title, String rule, int cap, int rower, String[][] items, int[][] pairs, int[] groups) {
        this.title = title;
        this.rule = rule;
        this.cap = cap;
        this.rower = rower;
        n = items.length;
        names = new String[n];
        kinds = new String[n];
        variants = new int[n];
        for (int i = 0; i < n; i++) {
            names[i] = items[i][0];
            kinds[i] = items[i][1];
            variants[i] = Integer.parseInt(items[i][2]);
        }
        this.pairs = pairs;
        this.groups = groups;
    }

    /** is this set of items allowed to be alone together on one bank? */
    public boolean validBank(int mask) {
        for (int[] p : pairs) {
            if ((mask >> p[0] & 1) != 0 && (mask >> p[1] & 1) != 0 && (p[2] < 0 || (mask >> p[2] & 1) == 0))
                return false;
        }
        if (groups != null) {
            int a = 0, b = 0;
            for (int i = 0; i < n; i++)
                if ((mask >> i & 1) != 0) {
                    if (groups[i] == 0) a++;
                    else b++;
                }
            if (a > 0 && b > a) return false;
        }
        return true;
    }

    /** the first rule broken by leaving these items alone together, as a readable Arabic sentence */
    public String brokenBy(int mask) {
        for (int[] p : pairs) {
            if ((mask >> p[0] & 1) != 0 && (mask >> p[1] & 1) != 0 && (p[2] < 0 || (mask >> p[2] & 1) == 0))
                return names[p[0]] + " و" + names[p[1]] + " لا يبقيان وحدهما";
        }
        if (groups != null) {
            int a = 0, b = 0;
            for (int i = 0; i < n; i++)
                if ((mask >> i & 1) != 0) {
                    if (groups[i] == 0) a++;
                    else b++;
                }
            if (a > 0 && b > a) return "اللصوص أكثر من الحراس";
        }
        return "الضفة غير آمنة";
    }

    /** shortest sequence of crossings from (left bank, boat side) to everything across */
    public ArrayList<Integer> solveFrom(int leftMask, int side) {
        int full = (1 << n) - 1;
        int start = leftMask * 2 + side, goal = 0 * 2 + 1;
        int[] prev = new int[(full + 1) * 2];
        int[] prevMove = new int[prev.length];
        for (int i = 0; i < prev.length; i++) prev[i] = -2;
        ArrayDeque<Integer> q = new ArrayDeque<Integer>();
        prev[start] = -1;
        q.add(start);
        while (!q.isEmpty()) {
            int st = q.poll();
            if (st == goal) {
                ArrayList<Integer> path = new ArrayList<Integer>();
                int s = st;
                while (prev[s] != -1) {
                    path.add(0, prevMove[s]);
                    s = prev[s];
                }
                return path;
            }
            int mask = st / 2, sd = st % 2;
            int bank = sd == 0 ? mask : (full & ~mask);
            for (int sub = 1; sub <= bank; sub++)
                if ((sub & bank) == sub && Integer.bitCount(sub) <= cap && (rower < 0 || (sub >> rower & 1) != 0)) {
                    int nm = sd == 0 ? (mask & ~sub) : (mask | sub);
                    int ns = nm * 2 + (1 - sd);
                    if (prev[ns] != -2) continue;
                    if (!validBank(nm) || !validBank(full & ~nm)) continue;
                    prev[ns] = st;
                    prevMove[ns] = sub;
                    q.add(ns);
                }
        }
        return null;
    }

    /** the number of crossings of the best solution from the start */
    public int bestMoves() {
        ArrayList<Integer> s = solveFrom((1 << n) - 1, 0);
        return s == null ? -1 : s.size();
    }
}
