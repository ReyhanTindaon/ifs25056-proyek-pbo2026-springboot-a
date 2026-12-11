package org.delcom.ifs25056springboot.adapter.presenter;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

public final class SvgCharts {
    private static final String[] PALETTE = {
            "#0072B2", "#B86B00", "#007A5E", "#A64D79", "#B04400", "#007EA8",
            "#9C8700", "#6350B5", "#007A7A", "#A83B58"
    };
    private static final BigDecimal FULL_CIRCLE = new BigDecimal("360");
    private final KapsulKunciPresenter presenter = new KapsulKunciPresenter();

    public String donut(List<Slice> slices) {
        validateSlices(slices);
        List<Slice> positive = slices.stream().filter(slice -> slice.percent().signum() > 0).toList();
        BigDecimal total = positive.stream().map(Slice::percent).reduce(BigDecimal.ZERO, BigDecimal::add);
        if (total.signum() == 0) {
            return "<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 360 220\" role=\"img\">"
                    + "<title>Distribusi porsi hak</title><desc>Belum ada kontribusi terverifikasi.</desc>"
                    + "<circle cx=\"110\" cy=\"100\" r=\"68\" fill=\"#808080\"/>"
                    + "<text x=\"110\" y=\"190\" fill=\"var(--kk-text)\" text-anchor=\"middle\">"
                    + "Belum ada kontribusi terverifikasi</text></svg>";
        }

        int height = Math.max(220, 32 * positive.size() + 24);
        StringBuilder svg = new StringBuilder("<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 700 ")
                .append(height).append("\" role=\"img\"><title>Distribusi porsi hak</title>")
                .append("<desc>Persentase hak setiap anggota ditampilkan sebagai irisan dan legenda.</desc>");
        List<BigDecimal> angles = angles(positive, total);
        double startRadians = -Math.PI / 2;
        for (int i = 0; i < positive.size(); i++) {
            Slice slice = positive.get(i);
            BigDecimal angle = angles.get(i);
            String color = PALETTE[i % PALETTE.length];
            if (positive.size() == 1) {
                svg.append("<circle cx=\"110\" cy=\"100\" r=\"68\" fill=\"none\" stroke=\"")
                        .append(color).append("\" stroke-width=\"40\" data-angle=\"360\"/>");
            } else {
                double endRadians = startRadians + Math.toRadians(angle.doubleValue());
                double x1 = 110 + 68 * Math.cos(startRadians);
                double y1 = 100 + 68 * Math.sin(startRadians);
                double x2 = 110 + 68 * Math.cos(endRadians);
                double y2 = 100 + 68 * Math.sin(endRadians);
                int largeArc = angle.compareTo(new BigDecimal("180")) > 0 ? 1 : 0;
                svg.append("<path d=\"M ").append(number(x1)).append(' ').append(number(y1))
                        .append(" A 68 68 0 ").append(largeArc).append(" 1 ")
                        .append(number(x2)).append(' ').append(number(y2))
                        .append("\" fill=\"none\" stroke=\"").append(color)
                        .append("\" stroke-width=\"40\" data-angle=\"").append(angle.stripTrailingZeros().toPlainString())
                        .append("\"/>");
                startRadians = endRadians;
            }
            BigDecimal displayPercent = slice.percent().multiply(new BigDecimal("100"))
                    .divide(total, 2, RoundingMode.HALF_UP);
            int y = 34 + i * 32;
            svg.append("<circle cx=\"205\" cy=\"").append(y - 5)
                    .append("\" r=\"6\" fill=\"").append(color).append("\"/>")
                    .append("<text x=\"220\" y=\"").append(y).append("\" fill=\"var(--kk-text)\">")
                    .append(escapeXml(slice.name())).append(" — ")
                    .append(presenter.formatPercent(displayPercent)).append("</text>");
        }
        return svg.append("</svg>").toString();
    }

    public String bar(List<BarItem> values) {
        validateBars(values);
        if (values.isEmpty()) {
            return emptyBar();
        }
        BigDecimal maximum = values.stream().map(BarItem::weightedValue).max(BigDecimal::compareTo).orElseThrow();
        int height = Math.max(72, values.size() * 42 + 24);
        StringBuilder svg = new StringBuilder("<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 760 ")
                .append(height).append("\" role=\"img\"><title>Nilai kontribusi terbobot per anggota</title>")
                .append("<desc>Nilai terbobot tiap anggota dibandingkan dengan batang horizontal.</desc>");
        for (int i = 0; i < values.size(); i++) {
            BarItem item = values.get(i);
            int y = 28 + i * 42;
            BigDecimal width = maximum.signum() == 0 ? BigDecimal.ZERO
                    : item.weightedValue().multiply(new BigDecimal("280"))
                    .divide(maximum, 2, RoundingMode.HALF_UP);
            svg.append("<text x=\"8\" y=\"").append(y + 5).append("\" fill=\"var(--kk-text)\">")
                    .append(escapeXml(item.name())).append("</text>")
                    .append("<rect x=\"220\" y=\"").append(y - 10).append("\" width=\"")
                    .append(width.toPlainString()).append("\" height=\"20\" rx=\"4\" fill=\"")
                    .append(PALETTE[i % PALETTE.length]).append("\"/>")
                    .append("<text x=\"510\" y=\"").append(y + 5).append("\" fill=\"var(--kk-text)\">")
                    .append(escapeXml(presenter.formatRupiah(item.weightedValue()))).append("</text>");
        }
        return svg.append("</svg>").toString();
    }

    private static List<BigDecimal> angles(List<Slice> slices, BigDecimal total) {
        List<BigDecimal> result = new ArrayList<>();
        BigDecimal allocated = BigDecimal.ZERO;
        for (int i = 0; i < slices.size(); i++) {
            BigDecimal angle = i == slices.size() - 1 ? FULL_CIRCLE.subtract(allocated)
                    : slices.get(i).percent().multiply(FULL_CIRCLE).divide(total, 6, RoundingMode.HALF_UP);
            result.add(angle);
            allocated = allocated.add(angle);
        }
        return result;
    }

    private static void validateSlices(List<Slice> slices) {
        if (slices == null) {
            throw new IllegalArgumentException("Data porsi wajib diisi");
        }
        for (Slice slice : slices) {
            if (slice == null || slice.name() == null || slice.percent() == null
                    || slice.percent().signum() < 0) {
                throw new IllegalArgumentException("Data porsi tidak valid");
            }
        }
    }

    private static void validateBars(List<BarItem> values) {
        if (values == null) {
            throw new IllegalArgumentException("Data batang wajib diisi");
        }
        for (BarItem item : values) {
            if (item == null || item.name() == null || item.weightedValue() == null
                    || item.weightedValue().signum() < 0) {
                throw new IllegalArgumentException("Data batang tidak valid");
            }
        }
    }

    private static String emptyBar() {
        return "<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 420 80\" role=\"img\">"
                + "<title>Nilai kontribusi terbobot per anggota</title>"
                + "<desc>Belum ada kontribusi terverifikasi.</desc>"
                + "<text x=\"12\" y=\"44\" fill=\"var(--kk-text)\">Belum ada kontribusi terverifikasi</text></svg>";
    }

    private static String escapeXml(String value) {
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&apos;");
    }

    private static String number(double value) {
        return BigDecimal.valueOf(value).setScale(3, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
    }

    public record Slice(String name, BigDecimal percent) { }

    public record BarItem(String name, BigDecimal weightedValue) { }
}
