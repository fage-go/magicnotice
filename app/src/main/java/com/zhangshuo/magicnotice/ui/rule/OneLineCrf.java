package com.zhangshuo.magicnotice.ui.rule;

import android.content.res.AssetManager;

import org.json.JSONArray;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Java inference for the two exported CRFs. No inference on the notification listener. */
final class OneLineCrf {
    private static OneLineCrf trigger, action;
    private final String[] labels;
    private final double[][] transition;
    private final Map<String, double[]> state = new HashMap<>();

    private OneLineCrf(AssetManager assets, String name) throws Exception {
        JSONObject model;
        try (InputStream in = assets.open(name);
             ByteArrayOutputStream bytes = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[4096];
            int n;
            while ((n = in.read(buffer)) != -1) {
                if (bytes.size() + n > 3000000) throw new IllegalArgumentException("Model size");
                bytes.write(buffer, 0, n);
            }
            model = new JSONObject(new String(bytes.toByteArray(), StandardCharsets.UTF_8));
        }
        JSONArray names = model.getJSONArray("labels"), tr = model.getJSONArray("transitions");
        labels = new String[names.length()];
        transition = new double[labels.length][labels.length];
        for (int i = 0; i < labels.length; i++) {
            labels[i] = names.getString(i);
            for (int j = 0; j < labels.length; j++) transition[i][j] = tr.getJSONArray(i).getDouble(j);
        }
        JSONObject weights = model.getJSONObject("weights");
        java.util.Iterator<String> it = weights.keys();
        while (it.hasNext()) {
            String key = it.next();
            JSONArray row = weights.getJSONArray(key);
            double[] data = new double[row.length()];
            for (int j = 0; j < data.length; j++) data[j] = row.getDouble(j);
            state.put(key, data);
        }
    }

    static synchronized Pair analyze(AssetManager assets, String text) throws Exception {
        if (trigger == null) trigger = new OneLineCrf(assets, "one-line-trigger.json");
        if (action == null) action = new OneLineCrf(assets, "one-line-action.json");
        return new Pair(trigger.decode(text), action.decode(text));
    }

    static final class Pair {
        final List<Span> triggers, actions;
        Pair(List<Span> triggers, List<Span> actions) { this.triggers = triggers; this.actions = actions; }
    }

    static final class Span {
        final String label, value;
        final int start, end;
        Span(String label, String value, int start, int end) {
            this.label = label; this.value = value; this.start = start; this.end = end;
        }
    }

    private List<Span> decode(String text) {
        List<String> chars = new ArrayList<>();
        int[] offsets = new int[text.length() + 1];
        for (int at = 0; at < text.length();) {
            int width = Character.charCount(text.codePointAt(at));
            offsets[chars.size()] = at;
            chars.add(text.substring(at, at + width));
            at += width;
        }
        offsets[chars.size()] = text.length();
        List<Span> spans = new ArrayList<>();
        if (chars.isEmpty()) return spans;
        int l = labels.length;
        int[][] prev = new int[chars.size()][l];
        double[] scores = new double[l];
        for (int i = 0; i < chars.size(); i++) {
            double[] emit = new double[l], next = new double[l];
            for (String key : features(chars, i)) {
                double[] w = state.get(key);
                if (w == null) continue;
                for (int j = 0; j < w.length; j += 2) emit[(int)w[j]] += w[j+1];
            }
            for (int j = 0; j < l; j++) {
                int bestIndex = 0;
                double best = i == 0 ? 0 : Double.NEGATIVE_INFINITY;
                if (i > 0) {
                    for (int k = 0; k < l; k++) {
                        double v = scores[k] + transition[k][j];
                        if (v > best) { best = v; bestIndex = k; }
                    }
                }
                next[j] = best + emit[j];
                prev[i][j] = bestIndex;
            }
            scores = next;
        }
        int bestIndex = 0;
        for (int j = 1; j < l; j++) if (scores[j] > scores[bestIndex]) bestIndex = j;
        String[] path = new String[chars.size()];
        for (int i = path.length - 1; i >= 0; i--) {
            path[i] = labels[bestIndex];
            bestIndex = prev[i][bestIndex];
        }
        String active = null;
        int start = 0;
        for (int i = 0; i <= path.length; i++) {
            String label = i == path.length ? "O" : path[i];
            if (active != null && !label.equals("I-" + active)) {
                spans.add(new Span(active, text.substring(offsets[start], offsets[i]), offsets[start], offsets[i]));
                active = null;
            }
            if (active == null && (label.startsWith("B-") || label.startsWith("I-"))) {
                active = label.substring(2); start = i;
            }
        }
        return spans;
    }

    private static String[] features(List<String> chars, int i) {
        String a=v(chars,i-3), b=v(chars,i-2), p=v(chars,i-1), c=v(chars,i), n=v(chars,i+1),
                d=v(chars,i+2), e=v(chars,i+3);
        return new String[]{"b","0="+c,"-1="+p,"+1="+n,"-2="+b,"+2="+d,"-3="+a,"+3="+e,
                "p0="+p+c,"0n="+c+n,"l2="+b+p,"r2="+n+d,"p0n="+p+c+n,
                "kind="+kind(chars.get(i)),"prevkind="+kind(p),"nextkind="+kind(n)};
    }

    private static String v(List<String> chars, int i) {
        if (i < 0) return "^";
        if (i >= chars.size()) return "$";
        String s = chars.get(i);
        return kind(s).equals("digit") ? "0" : s.toLowerCase(Locale.ROOT);
    }

    private static String kind(String c) {
        int x = c.codePointAt(0);
        if (x >= '0' && x <= '9') return "digit";
        if ((x >= 'a' && x <= 'z') || (x >= 'A' && x <= 'Z')) return "latin";
        if (x >= 0x3400 && x <= 0x9fff) return "han";
        return "other";
    }
}
