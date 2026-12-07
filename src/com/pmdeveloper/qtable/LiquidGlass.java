package com.pmdeveloper.qtable;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * 2026 Minimalist Architectural Design System (Apple Ceramic Light & Linear Carbon Dark).
 * Replaces dated glossy highlights and rainbow aurora blobs with calm neutral canvases,
 * crisp 1px architectural hairlines, neutral soft elevation, and WCAG AAA opaque solid CTAs.
 */
public final class LiquidGlass {
    private LiquidGlass() {}

    public static int dp(Context ctx, int v) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, v, ctx.getResources().getDisplayMetrics()));
    }

    /** Emerald-Mint-Sky Pastel Aurora backdrop (True 3D Liquid Glass). */
    public static Drawable canvasBackdrop(boolean light) {
        return new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                light
                        ? new int[]{Color.parseColor("#DCFCE7"), Color.parseColor("#E0F2FE"), Color.parseColor("#ECFDF5")}
                        : new int[]{Color.parseColor("#081412"), Color.parseColor("#0C1E26"), Color.parseColor("#0F172A")});
    }

    private static Drawable smoothLayered(Context ctx, int radiusDp, GradientDrawable.Orientation orient, int[] fills, int sheenCol) {
        int r = dp(ctx, radiusDp);
        GradientDrawable body = new GradientDrawable(orient, fills);
        body.setCornerRadius(r);
        GradientDrawable sheen = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{sheenCol, Color.TRANSPARENT, Color.TRANSPARENT});
        sheen.setCornerRadius(r);
        return new LayerDrawable(new Drawable[]{body, sheen});
    }

    /** Borderless frosted 3D Liquid Glass surface. */
    public static Drawable surface(Context ctx, int radiusDp, boolean light, int accentTint, boolean interactive) {
        int r = Math.max(radiusDp, 16);
        int rPx = dp(ctx, r);
        int[] fills;
        if (accentTint != 0) {
            int cr = Color.red(accentTint), cg = Color.green(accentTint), cb = Color.blue(accentTint);
            int top = blendOver(light ? Color.WHITE : Color.parseColor("#18202C"), cr, cg, cb, light ? 0.08f : 0.16f);
            int bot = blendOver(light ? Color.parseColor("#EFFAF6") : Color.parseColor("#121922"), cr, cg, cb, light ? 0.14f : 0.22f);
            fills = new int[]{Color.argb(light ? 236 : 226, Color.red(top), Color.green(top), Color.blue(top)),
                    Color.argb(light ? 216 : 212, Color.red(bot), Color.green(bot), Color.blue(bot))};
        } else {
            fills = light
                    ? new int[]{Color.parseColor("#EEFFFFFF"), Color.parseColor("#D4F2FBF7"), Color.parseColor("#C2E6F7F2")}
                    : new int[]{Color.parseColor("#E21B2834"), Color.parseColor("#DA141F29"), Color.parseColor("#D60F171F")};
        }
        Drawable body = smoothLayered(ctx, r, GradientDrawable.Orientation.TOP_BOTTOM,
                fills, light ? Color.parseColor("#6EFFFFFF") : Color.parseColor("#26FFFFFF"));
        if (!interactive) return body;
        int rippleColor = light ? Color.argb(20, 9, 9, 11) : Color.argb(28, 255, 255, 255);
        GradientDrawable mask = new GradientDrawable();
        mask.setColor(Color.WHITE);
        mask.setCornerRadius(rPx);
        return new RippleDrawable(ColorStateList.valueOf(rippleColor), body, mask);
    }

    /** High-opacity modal surface so screen content underneath never bleeds through dialogs. */
    public static Drawable modalSurface(Context ctx, int radiusDp, boolean light) {
        return smoothLayered(ctx, Math.max(radiusDp, 24), GradientDrawable.Orientation.TOP_BOTTOM,
                light
                        ? new int[]{Color.parseColor("#FAFFFFFF"), Color.parseColor("#F5F4FCF9"), Color.parseColor("#F2ECF8F4")}
                        : new int[]{Color.parseColor("#FA121D26"), Color.parseColor("#F80E171F"), Color.parseColor("#F60A1219")},
                light ? Color.parseColor("#58FFFFFF") : Color.parseColor("#22FFFFFF"));
    }

    /** Smooth 3D floating popup pill for active states & primary buttons. */
    public static Drawable solidPill(Context ctx, int radiusDp, int fillColor) {
        int r = Math.max(radiusDp, 18);
        int rPx = dp(ctx, r);
        Drawable body = smoothLayered(ctx, r, GradientDrawable.Orientation.TL_BR,
                new int[]{fillColor, fillColor, Color.argb(248,
                        Math.max(0, Color.red(fillColor) - 22),
                        Math.max(0, Color.green(fillColor) - 22),
                        Math.max(0, Color.blue(fillColor) - 16))},
                Color.parseColor("#40FFFFFF"));
        double lum = luminance(fillColor);
        int rippleColor = (lum > 165.0) ? Color.argb(24, 9, 9, 11) : Color.argb(40, 255, 255, 255);
        GradientDrawable mask = new GradientDrawable();
        mask.setColor(Color.WHITE);
        mask.setCornerRadius(rPx);
        return new RippleDrawable(ColorStateList.valueOf(rippleColor), body, mask);
    }

    /** Returns WCAG AAA high-contrast ink (#09090B or #FFFFFF) for any opaque background color. */
    public static int contrastText(int bgColor) {
        return luminance(bgColor) > 158.0 ? Color.parseColor("#09090B") : Color.WHITE;
    }

    /** Borderless recessed track for segmented controls. */
    public static Drawable segmentedTrack(Context ctx, int radiusDp, boolean light) {
        return smoothLayered(ctx, Math.max(radiusDp, 16), GradientDrawable.Orientation.TOP_BOTTOM,
                light
                        ? new int[]{Color.parseColor("#C8FFFFFF"), Color.parseColor("#AEE2F4EE")}
                        : new int[]{Color.parseColor("#CC111922"), Color.parseColor("#B80C1219")},
                light ? Color.parseColor("#44FFFFFF") : Color.parseColor("#18FFFFFF"));
    }

    /** Crisp floating active thumb for segmented controls (borderless). */
    public static Drawable segmentedThumb(Context ctx, int radiusDp, boolean light) {
        return smoothLayered(ctx, Math.max(radiusDp, 14), GradientDrawable.Orientation.TOP_BOTTOM,
                light
                        ? new int[]{Color.parseColor("#FAFFFFFF"), Color.parseColor("#EAF4FDF9")}
                        : new int[]{Color.parseColor("#EE253442"), Color.parseColor("#E81B2734")},
                light ? Color.parseColor("#66FFFFFF") : Color.parseColor("#24FFFFFF"));
    }

    /** Borderless 3D Liquid Glass squircle tile for Home grid apps. */
    public static Drawable gemTile(Context ctx, int radiusDp, boolean light, int accentColor) {
        int r = Math.max(radiusDp, 18);
        int rPx = dp(ctx, r);
        int cr = Color.red(accentColor), cg = Color.green(accentColor), cb = Color.blue(accentColor);
        Drawable body = smoothLayered(ctx, r, GradientDrawable.Orientation.TOP_BOTTOM,
                light
                        ? new int[]{Color.parseColor("#EEFFFFFF"), Color.parseColor("#D8F1FBF7")}
                        : new int[]{Color.parseColor("#E41D2834"), Color.parseColor("#DC141C26")},
                light ? Color.parseColor("#68FFFFFF") : Color.parseColor("#24FFFFFF"));
        int rippleColor = Color.argb(light ? 26 : 42, cr, cg, cb);
        GradientDrawable mask = new GradientDrawable();
        mask.setColor(Color.WHITE);
        mask.setCornerRadius(rPx);
        return new RippleDrawable(ColorStateList.valueOf(rippleColor), body, mask);
    }

    /** Borderless frosted dock / navigation pill. */
    public static Drawable dockSurface(Context ctx, int radiusDp, boolean light) {
        return smoothLayered(ctx, Math.max(radiusDp, 24), GradientDrawable.Orientation.TOP_BOTTOM,
                light
                        ? new int[]{Color.parseColor("#EEFFFFFF"), Color.parseColor("#DCEBF9F4")}
                        : new int[]{Color.parseColor("#EE16212B"), Color.parseColor("#E6101820")},
                light ? Color.parseColor("#60FFFFFF") : Color.parseColor("#22FFFFFF"));
    }

    /** Sleek 3D CTA pill with multi-stop gradient & top sheen. */
    public static Drawable ctaPill(Context ctx, int radiusDp, int startColor, int endColor) {
        int r = Math.max(radiusDp, 20);
        int rPx = dp(ctx, r);
        Drawable bg = smoothLayered(ctx, r, GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{startColor, endColor}, Color.parseColor("#44FFFFFF"));
        double avgLum = (luminance(startColor) + luminance(endColor)) * 0.5;
        int rippleColor = (avgLum > 165.0) ? Color.argb(24, 9, 9, 11) : Color.argb(44, 255, 255, 255);
        GradientDrawable mask = new GradientDrawable();
        mask.setColor(Color.WHITE);
        mask.setCornerRadius(rPx);
        return new RippleDrawable(ColorStateList.valueOf(rippleColor), bg, mask);
    }

    /** Wide diffused Liquid Glass elevation shadows. */
    public static void elevate(View view, int elevationDp, int tintColor, boolean light) {
        if (view == null) return;
        int clampedDp = Math.max(4, Math.min(elevationDp, 14));
        if (Build.VERSION.SDK_INT >= 21) {
            view.setElevation(dp(view.getContext(), clampedDp));
        }
        if (Build.VERSION.SDK_INT >= 28) {
            int ambAlpha = light ? 44 : 115;
            int spotAlpha = light ? 64 : 155;
            view.setOutlineAmbientShadowColor(Color.argb(ambAlpha, Color.red(tintColor), Color.green(tintColor), Color.blue(tintColor)));
            view.setOutlineSpotShadowColor(Color.argb(spotAlpha, Color.red(tintColor), Color.green(tintColor), Color.blue(tintColor)));
        }
    }

    public static void attachPressScale(View v) {
        if (v == null) return;
        v.setOnTouchListener((view, ev) -> {
            int act = ev.getActionMasked();
            if (act == MotionEvent.ACTION_DOWN) {
                view.animate().scaleX(0.975f).scaleY(0.975f).setDuration(100).start();
            } else if (act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_CANCEL) {
                view.animate().scaleX(1f).scaleY(1f).setDuration(160).start();
            }
            return false;
        });
    }

    /** Flat soft-tinted squircle icon well with crisp vector icon (no gloss or drop halo). */
    public static FrameLayout iconWell(Context ctx, int drawableRes, int boxDp, int iconDp,
                                       int accentColor, boolean light) {
        FrameLayout box = new FrameLayout(ctx);
        int cr = Color.red(accentColor), cg = Color.green(accentColor), cb = Color.blue(accentColor);
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(ctx, Math.round(boxDp * 0.30f)));
        bg.setColor(Color.argb(light ? 24 : 38, cr, cg, cb));
        box.setBackground(bg);

        ImageView iv = new ImageView(ctx);
        iv.setImageResource(drawableRes);
        iv.setColorFilter(light ? darkenForLight(accentColor) : lightenForDark(accentColor));
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        iv.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(dp(ctx, iconDp), dp(ctx, iconDp), Gravity.CENTER);
        box.addView(iv, lp);
        return box;
    }

    /** Clean standalone tinted vector icon (decorative beside text). */
    public static ImageView icon(Context ctx, int drawableRes, int sizeDp, int tintColor) {
        ImageView iv = new ImageView(ctx);
        iv.setImageResource(drawableRes);
        iv.setColorFilter(tintColor);
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        iv.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        iv.setLayoutParams(new LinearLayout.LayoutParams(dp(ctx, sizeDp), dp(ctx, sizeDp)));
        return iv;
    }

    /** Crisp vector icon + label action pill matching OCR action bars. */
    public static LinearLayout vectorActionPill(Context ctx, int iconRes, String label,
                                                int bgColor, int fgColor,
                                                View.OnClickListener onClick) {
        LinearLayout pill = new LinearLayout(ctx);
        pill.setOrientation(LinearLayout.HORIZONTAL);
        pill.setGravity(Gravity.CENTER);
        pill.setBackground(solidPill(ctx, 20, bgColor));
        pill.setPadding(dp(ctx, 12), dp(ctx, 10), dp(ctx, 12), dp(ctx, 10));
        elevate(pill, 9, bgColor, luminance(bgColor) > 158.0);
        attachPressScale(pill);
        pill.setClickable(true);
        pill.setFocusable(true);
        if (onClick != null) pill.setOnClickListener(onClick);

        if (iconRes != 0) {
            ImageView iv = icon(ctx, iconRes, 16, fgColor);
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(ctx, 16), dp(ctx, 16));
            if (label != null && !label.isEmpty()) ilp.rightMargin = dp(ctx, 6);
            iv.setLayoutParams(ilp);
            pill.addView(iv);
        }
        if (label != null && !label.isEmpty()) {
            TextView tv = new TextView(ctx);
            tv.setText(label);
            tv.setTextColor(fgColor);
            tv.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 12.5f);
            tv.setTypeface(Typeface.DEFAULT_BOLD);
            tv.setSingleLine(true);
            pill.addView(tv);
        }
        return pill;
    }

    /** Compact square vector icon button (matching OCR result icon buttons). */
    public static FrameLayout vectorIconSquare(Context ctx, int iconRes, int sizeDp, int iconDp,
                                               int bgColor, int iconTint, boolean enabled,
                                               View.OnClickListener onClick) {
        FrameLayout btn = new FrameLayout(ctx);
        btn.setBackground(solidPill(ctx, 10, bgColor));
        btn.setClickable(enabled);
        btn.setFocusable(enabled);
        btn.setEnabled(enabled);
        btn.setAlpha(enabled ? 1.0f : 0.45f);
        if (enabled && onClick != null) btn.setOnClickListener(onClick);

        ImageView iv = new ImageView(ctx);
        iv.setImageResource(iconRes);
        iv.setColorFilter(iconTint);
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        iv.setLayoutParams(new FrameLayout.LayoutParams(dp(ctx, iconDp), dp(ctx, iconDp), Gravity.CENTER));
        btn.addView(iv);
        return btn;
    }

    /** Unified vector result action bar (Save | Share | optional 3rd button when non-null). */
    public static LinearLayout buildResultActionRow(Context ctx,
                                                    View.OnClickListener onSave,
                                                    View.OnClickListener onShare,
                                                    String thirdLabel,
                                                    int thirdIconRes,
                                                    View.OnClickListener onThird) {
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout saveBtn = vectorActionPill(ctx, R.drawable.ic_save, AppLang.t("บันทึก"), 0xFF10B981, Color.WHITE, onSave);
        saveBtn.setLayoutParams(new LinearLayout.LayoutParams(0, dp(ctx, 42), 1f));
        row.addView(saveBtn);

        View g1 = new View(ctx);
        g1.setLayoutParams(new LinearLayout.LayoutParams(dp(ctx, 8), 1));
        row.addView(g1);

        LinearLayout shareBtn = vectorActionPill(ctx, R.drawable.ic_share, AppLang.t("แชร์"), 0xFF4F46E5, Color.WHITE, onShare);
        shareBtn.setLayoutParams(new LinearLayout.LayoutParams(0, dp(ctx, 42), 1f));
        row.addView(shareBtn);

        if (thirdLabel != null && !thirdLabel.isEmpty() && onThird != null) {
            View g2 = new View(ctx);
            g2.setLayoutParams(new LinearLayout.LayoutParams(dp(ctx, 8), 1));
            row.addView(g2);

            LinearLayout thirdBtn = vectorActionPill(ctx, thirdIconRes, thirdLabel, 0xFF2563EB, Color.WHITE, onThird);
            thirdBtn.setLayoutParams(new LinearLayout.LayoutParams(0, dp(ctx, 42), 1.15f));
            row.addView(thirdBtn);
        }

        return row;
    }

    /**
     * Draws a diagonal copy-certification stamp with two parallel channel lines
     * and the label text strictly centered inside the channel at the exact same angle.
     */
    public static void drawDiagonalChannelStamp(Canvas canvas,
                                                float cx,
                                                float cy,
                                                float spanLen,
                                                float angleDeg,
                                                String text,
                                                float textSizePx,
                                                boolean drawCrossLines,
                                                int color) {
        String clean = (text != null) ? text.trim() : "";
        if (!drawCrossLines && clean.isEmpty()) return;

        Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
        tp.setColor(color);
        tp.setTypeface(Typeface.DEFAULT_BOLD);
        tp.setTextSize(textSizePx);
        tp.setTextAlign(Paint.Align.CENTER);

        Paint.FontMetrics fm = tp.getFontMetrics();
        float textW = clean.isEmpty() ? 0f : tp.measureText(clean);
        float textH = fm.descent - fm.ascent;
        float halfSpan = Math.max(spanLen * 0.5f, textW * 0.55f);
        float halfGap = Math.max(textSizePx * 0.80f, textH * 0.70f);

        canvas.save();
        canvas.rotate(angleDeg, cx, cy);

        if (drawCrossLines) {
            Paint lp = new Paint(Paint.ANTI_ALIAS_FLAG);
            int alpha = Math.max(110, Math.round(Color.alpha(color) * 0.72f));
            lp.setColor(Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color)));
            lp.setStrokeWidth(Math.max(2f, textSizePx * 0.085f));
            lp.setStrokeCap(Paint.Cap.ROUND);
            canvas.drawLine(cx - halfSpan, cy - halfGap, cx + halfSpan, cy - halfGap, lp);
            canvas.drawLine(cx - halfSpan, cy + halfGap, cx + halfSpan, cy + halfGap, lp);
        }

        if (!clean.isEmpty()) {
            float baselineY = cy - (fm.ascent + fm.descent) * 0.5f;
            canvas.drawText(clean, cx, baselineY, tp);
        }

        canvas.restore();
    }

    public static double luminance(int color) {
        return 0.299 * Color.red(color) + 0.587 * Color.green(color) + 0.114 * Color.blue(color);
    }

    private static int blendOver(int baseColor, int r, int g, int b, float alpha) {
        float inv = 1.0f - alpha;
        int outR = Math.round(Color.red(baseColor) * inv + r * alpha);
        int outG = Math.round(Color.green(baseColor) * inv + g * alpha);
        int outB = Math.round(Color.blue(baseColor) * inv + b * alpha);
        return Color.rgb(outR, outG, outB);
    }

    private static int darkenForLight(int c) {
        int r = Math.max(0, Math.round(Color.red(c) * 0.80f));
        int g = Math.max(0, Math.round(Color.green(c) * 0.80f));
        int b = Math.max(0, Math.round(Color.blue(c) * 0.80f));
        return Color.rgb(r, g, b);
    }

    private static int lightenForDark(int c) {
        int r = Math.min(255, Math.round(Color.red(c) + (255 - Color.red(c)) * 0.22f));
        int g = Math.min(255, Math.round(Color.green(c) + (255 - Color.green(c)) * 0.22f));
        int b = Math.min(255, Math.round(Color.blue(c) + (255 - Color.blue(c)) * 0.22f));
        return Color.rgb(r, g, b);
    }
}
