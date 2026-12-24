package com.example.inspection.report;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.DoubleStream;

import org.openpdf.text.Document;
import org.openpdf.text.Element;
import org.openpdf.text.Font;
import org.openpdf.text.Image;
import org.openpdf.text.PageSize;
import org.openpdf.text.Paragraph;
import org.openpdf.text.Phrase;
import org.openpdf.text.Rectangle;
import org.openpdf.text.pdf.BaseFont;
import org.openpdf.text.pdf.ColumnText;
import org.openpdf.text.pdf.PdfContentByte;
import org.openpdf.text.pdf.PdfPCell;
import org.openpdf.text.pdf.PdfPTable;
import org.openpdf.text.pdf.PdfPageEventHelper;
import org.openpdf.text.pdf.PdfTemplate;
import org.openpdf.text.pdf.PdfWriter;

import com.example.inspection.appointment.Appointment;
import com.example.inspection.inspection.Inspection;
import com.example.inspection.inspection.InspectionResult;
import com.example.inspection.measurement.Axle;
import com.example.inspection.measurement.BrakeBench;
import com.example.inspection.measurement.BrakeTest;
import com.example.inspection.measurement.BrakeVerdict;
import com.example.inspection.measurement.DamageFinding;
import com.example.inspection.vehicle.Vehicle;

/** Layout of the inspection report. Only formats what it is given; decides nothing. */
class InspectionReportPdf {

    record Photo(List<DamageFinding> findings, byte[] jpeg) {
    }

    private static final Color INK = new Color(0x1b2226);
    private static final Color MUTED = new Color(0x5a6469);
    private static final Color LINE = new Color(0xd9dedf);
    private static final Color OK = new Color(0x0b6b34);
    private static final Color WARN = new Color(0x865300);
    private static final Color BAD = new Color(0xb3261e);
    // Same series colours as in the web panel.
    private static final Color LEFT = new Color(0x257de0);
    private static final Color RIGHT = new Color(0xf47230);

    // Embedded, because the standard PDF fonts have no Turkish letters.
    private static final BaseFont REGULAR = font("liberation/LiberationSans-Regular.ttf");
    private static final BaseFont BOLD = font("liberation/LiberationSans-Bold.ttf");

    private final DateTimeFormatter dateTime;

    InspectionReportPdf(ZoneId zone) {
        this.dateTime = DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm", Locale.ENGLISH).withZone(zone);
    }

    /** @param brakeTests oldest first; @param validUntil null unless the vehicle passed */
    byte[] render(Appointment appointment, Inspection inspection, LocalDate validUntil, List<BrakeTest> brakeTests,
            List<Photo> photos) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document document = new Document(PageSize.A4, 42, 42, 40, 50);
        PdfWriter writer = PdfWriter.getInstance(document, out);
        writer.setPageEvent(new Footer());
        document.addTitle("Inspection report " + appointment.getVehicle().getPlate());
        document.open();

        document.add(header(appointment, inspection));
        document.add(facts(appointment, inspection, validUntil));
        if (inspection.getNotes() != null) {
            document.add(heading("Notes"));
            document.add(new Paragraph(14, inspection.getNotes(), regular(10, INK)));
        }
        document.add(heading("Brake test"));
        addBrakes(document, writer, brakeTests);
        document.add(heading("Damage photos"));
        addPhotos(document, photos);

        document.close();
        return out.toByteArray();
    }

    private PdfPTable header(Appointment appointment, Inspection inspection) {
        PdfPTable table = table(3, 1);
        PdfPCell title = cell(new Paragraph(24, "Vehicle inspection report", bold(20, INK)));
        var station = appointment.getSlot().getStation();
        title.addElement(new Paragraph(15, station.getName() + ", " + station.getCity() + "  ·  Report no. "
                + inspection.getId(), regular(10, MUTED)));
        table.addCell(title);

        boolean passed = inspection.getResult() == InspectionResult.PASSED;
        PdfPCell result = new PdfPCell(new Phrase(inspection.getResult().name(), bold(15, Color.WHITE)));
        result.setBackgroundColor(passed ? OK : BAD);
        result.setBorder(Rectangle.NO_BORDER);
        result.setHorizontalAlignment(Element.ALIGN_CENTER);
        result.setVerticalAlignment(Element.ALIGN_MIDDLE);
        table.addCell(result);
        table.setSpacingAfter(16);
        return table;
    }

    private PdfPTable facts(Appointment appointment, Inspection inspection, LocalDate validUntil) {
        Vehicle vehicle = appointment.getVehicle();
        DateTimeFormatter date = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH);
        PdfPTable table = table(1, 1, 1);
        fact(table, "Plate", vehicle.getPlate());
        fact(table, "Vehicle", vehicle.getBrand() + " " + vehicle.getModel()
                + (vehicle.getModelYear() == null ? "" : ", " + vehicle.getModelYear()));
        fact(table, "Owner", vehicle.getOwner().getFullName());
        fact(table, "Inspected", dateTime.format(inspection.getInspectedAt()));
        fact(table, "Technician", inspection.getInspector().getFullName());
        if (validUntil != null) {
            fact(table, "Valid until", date.format(validUntil));
        } else {
            fact(table, "Re-inspection by", date.format(inspection.getReinspectionDeadline()));
        }
        return table;
    }

    private void fact(PdfPTable table, String label, String value) {
        PdfPCell cell = cell(new Paragraph(11, label, regular(8.5f, MUTED)));
        cell.addElement(new Paragraph(14, value, bold(11, INK)));
        cell.setBorder(Rectangle.TOP);
        cell.setBorderColor(LINE);
        cell.setPaddingBottom(9);
        table.addCell(cell);
    }

    private void addBrakes(Document document, PdfWriter writer, List<BrakeTest> tests) {
        if (tests.isEmpty()) {
            document.add(new Paragraph(14, "No brake test was made.", regular(10, INK)));
            return;
        }
        Map<Axle, BrakeTest> latest = new EnumMap<>(Axle.class);
        tests.forEach(t -> latest.put(t.getAxle(), t)); // oldest first, so the last one stays

        PdfPTable table = table(1, 1.1f, 1, 1, 1.2f, 2.2f, 1.9f);
        for (String title : List.of("Axle", "Result", "Left", "Right", "Imbalance", "Reasons", "Measured")) {
            table.addCell(rowCell(title, regular(8.5f, MUTED)));
        }
        for (BrakeTest t : latest.values()) {
            table.addCell(rowCell(name(t.getAxle()), bold(10, INK)));
            table.addCell(rowCell(t.getVerdict().name(), bold(10, colour(t.getVerdict()))));
            table.addCell(rowCell(format("%.0f N", t.getLeftForceN()), regular(10, INK)));
            table.addCell(rowCell(format("%.0f N", t.getRightForceN()), regular(10, INK)));
            table.addCell(rowCell(format("%.1f %%", t.getImbalancePct()), regular(10, INK)));
            table.addCell(rowCell(t.getFlags().isEmpty() ? "–"
                    : String.join(", ", t.getFlags()).toLowerCase(Locale.ROOT).replace('_', ' '), regular(10, INK)));
            table.addCell(rowCell(dateTime.format(t.getMeasuredAt()), regular(10, INK)));
        }
        document.add(table);
        int repeated = tests.size() - latest.size();
        if (repeated > 0) {
            document.add(new Paragraph(16, "The latest test of each axle counts. Earlier tests, not shown: "
                    + repeated + ".", regular(8.5f, MUTED)));
        }

        List<BrakeTest> withCurve = latest.values().stream().filter(t -> t.getCurve() != null).toList();
        if (withCurve.isEmpty()) {
            return;
        }
        double highest = withCurve.stream().map(BrakeTest::getCurve)
                .flatMapToDouble(c -> DoubleStream.concat(
                        Arrays.stream(c.leftN()), Arrays.stream(c.rightN())))
                .max().orElse(0);
        // One scale for both graphs, or a weak axle would look as strong as a good one.
        int top = Math.max(4, (int) Math.ceil(highest / 1000)) * 1000;
        PdfPTable graphs = table(1, 1);
        graphs.setSpacingBefore(12);
        graphs.setKeepTogether(true);
        for (BrakeTest t : withCurve) {
            PdfPCell cell = cell(graph(writer, t, top));
            cell.setPaddingRight(12);
            graphs.addCell(cell);
        }
        graphs.completeRow();
        document.add(graphs);
    }

    private Image graph(PdfWriter writer, BrakeTest test, int top) {
        float width = 245;
        float height = 140;
        float x0 = 30;
        float y0 = 16;
        float plotWidth = width - x0 - 8;
        float plotHeight = height - y0 - 26;
        BrakeBench.Curve curve = test.getCurve();
        int points = Math.min(curve.leftN().length, curve.rightN().length);
        float seconds = Math.max(1, points * curve.stepMs() / 1000f);
        PdfTemplate g = writer.getDirectContent().createTemplate(width, height);

        text(g, BOLD, 9, INK, Element.ALIGN_LEFT, name(test.getAxle()) + " axle, force in N", 0, height - 9);
        key(g, LEFT, "Left", width - 76, height - 9);
        key(g, RIGHT, "Right", width - 38, height - 9);
        g.setLineWidth(0.5f);
        g.setColorStroke(LINE);
        for (int n = 0; n <= top; n += 1000) {
            float y = y0 + plotHeight * n / top;
            g.moveTo(x0, y);
            g.lineTo(x0 + plotWidth, y);
            g.stroke();
            text(g, REGULAR, 7, MUTED, Element.ALIGN_RIGHT, format("%,d", n), x0 - 4, y - 2.5f);
        }
        for (int s = 0; s <= seconds; s++) {
            text(g, REGULAR, 7, MUTED, Element.ALIGN_CENTER, s + " s", x0 + plotWidth * s / seconds, y0 - 10);
        }
        g.setLineWidth(1.4f);
        g.setLineJoin(PdfContentByte.LINE_JOIN_ROUND);
        line(g, LEFT, curve.leftN(), points, x0, y0, plotWidth / (seconds * 1000 / curve.stepMs()), plotHeight / top);
        line(g, RIGHT, curve.rightN(), points, x0, y0, plotWidth / (seconds * 1000 / curve.stepMs()),
                plotHeight / top);
        return Image.getInstance(g);
    }

    private static void line(PdfContentByte g, Color colour, double[] values, int points, float x0, float y0,
            float xStep, float yScale) {
        g.setColorStroke(colour);
        for (int i = 0; i < points; i++) {
            float x = x0 + i * xStep;
            float y = y0 + (float) Math.max(0, values[i]) * yScale;
            if (i == 0) {
                g.moveTo(x, y);
            } else {
                g.lineTo(x, y);
            }
        }
        g.stroke();
    }

    private static void key(PdfContentByte g, Color colour, String label, float x, float y) {
        g.setColorStroke(colour);
        g.setLineWidth(2);
        g.moveTo(x, y + 2.5f);
        g.lineTo(x + 9, y + 2.5f);
        g.stroke();
        text(g, REGULAR, 8, INK, Element.ALIGN_LEFT, label, x + 12, y);
    }

    private static void text(PdfContentByte g, BaseFont font, float size, Color colour, int align, String text,
            float x, float y) {
        g.beginText();
        g.setFontAndSize(font, size);
        g.setColorFill(colour);
        g.showTextAligned(align, text, x, y, 0);
        g.endText();
    }

    private void addPhotos(Document document, List<Photo> photos) {
        if (photos.isEmpty()) {
            document.add(new Paragraph(14, "No photo was analysed.", regular(10, INK)));
            return;
        }
        document.add(new Paragraph(13, "Marked by an AI model that misses most damage. It did not decide the result.",
                regular(8.5f, MUTED)));
        PdfPTable table = table(1, 1);
        table.setSpacingBefore(8);
        for (Photo photo : photos) {
            PdfPCell cell = cell(image(photo.jpeg()));
            String found = photo.findings().stream()
                    .map(f -> f.label() + format(" (%.0f%%)", f.confidence() * 100))
                    .collect(Collectors.joining(", "));
            cell.addElement(new Paragraph(13, found.isEmpty() ? "Nothing detected" : found, regular(9, INK)));
            cell.setPaddingRight(8);
            cell.setPaddingBottom(12);
            table.addCell(cell);
        }
        table.completeRow();
        table.setSplitRows(false);
        document.add(table);
    }

    private static Image image(byte[] jpeg) {
        try {
            Image image = Image.getInstance(jpeg);
            image.scaleToFit(240, 200);
            return image;
        } catch (IOException e) {
            throw new IllegalStateException("The stored photo cannot be read", e);
        }
    }

    /** On every page, so that a printed page cannot be mistaken for an official document. */
    private static class Footer extends PdfPageEventHelper {
        @Override
        public void onEndPage(PdfWriter writer, Document document) {
            Font small = regular(8, MUTED);
            ColumnText.showTextAligned(writer.getDirectContent(), Element.ALIGN_LEFT, new Phrase(
                    "Portfolio project with synthetic brake data. Not an official document.", small),
                    document.left(), 28, 0);
            ColumnText.showTextAligned(writer.getDirectContent(), Element.ALIGN_RIGHT,
                    new Phrase("Page " + writer.getPageNumber(), small), document.right(), 28, 0);
        }
    }

    private static Paragraph heading(String text) {
        Paragraph heading = new Paragraph(16, text, bold(12.5f, INK));
        heading.setSpacingBefore(14);
        heading.setSpacingAfter(5);
        return heading;
    }

    private static PdfPTable table(float... widths) {
        PdfPTable table = new PdfPTable(widths);
        table.setWidthPercentage(100);
        table.getDefaultCell().setBorder(Rectangle.NO_BORDER);
        return table;
    }

    private static PdfPCell cell(Element content) {
        PdfPCell cell = new PdfPCell();
        cell.setBorder(Rectangle.NO_BORDER);
        cell.setPadding(0);
        cell.addElement(content);
        return cell;
    }

    private static PdfPCell rowCell(String text, Font font) {
        PdfPCell cell = new PdfPCell(new Phrase(text, font));
        cell.setBorder(Rectangle.BOTTOM);
        cell.setBorderColor(LINE);
        cell.setPadding(0);
        cell.setPaddingTop(4);
        cell.setPaddingBottom(6);
        cell.setPaddingRight(4);
        return cell;
    }

    private static Color colour(BrakeVerdict verdict) {
        return switch (verdict) {
            case PASS -> OK;
            case WARN -> WARN;
            case FAIL, INVALID -> BAD;
        };
    }

    private static String name(Axle axle) {
        return axle == Axle.FRONT ? "Front" : "Rear";
    }

    private static String format(String pattern, Object... values) {
        return String.format(Locale.ENGLISH, pattern, values);
    }

    private static Font regular(float size, Color colour) {
        return new Font(REGULAR, size, Font.NORMAL, colour);
    }

    private static Font bold(float size, Color colour) {
        return new Font(BOLD, size, Font.NORMAL, colour);
    }

    private static BaseFont font(String resource) {
        try {
            return BaseFont.createFont(resource, BaseFont.IDENTITY_H, BaseFont.EMBEDDED);
        } catch (IOException e) {
            throw new IllegalStateException("Font missing: " + resource, e);
        }
    }
}
