package fr.clementgre.pdf4teachers.ai;

import fr.clementgre.pdf4teachers.datasaving.UserData;
import fr.clementgre.pdf4teachers.document.editions.Edition;
import fr.clementgre.pdf4teachers.document.editions.elements.Element;
import fr.clementgre.pdf4teachers.document.editions.elements.GradeElement;
import fr.clementgre.pdf4teachers.interfaces.windows.MainWindow;
import fr.clementgre.pdf4teachers.interfaces.windows.language.TR;
import fr.clementgre.pdf4teachers.utils.dialogs.alerts.ButtonPosition;
import fr.clementgre.pdf4teachers.utils.dialogs.alerts.CustomAlert;
import javafx.scene.control.Alert;
import javafx.scene.control.Label;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.io.File;
import java.math.BigDecimal;
import java.math.MathContext;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Tools menu dialog: final marks and footprint of the grading help. */
public class GradingReport {

    /** Energy of a phone battery in Wh: 4,000 mAh at 3.85 V. */
    private static final double PHONE_WH = 15;

    /**
     * Albert gives no water. EcoLogits formula with Albert's values: 1.8 L/kWh on site, PUE 1.2, 3.6737 L/kWh for French electricity.
     * The kWh given already include the PUE.
     */
    static final double WATER_L_PER_KWH = 1.8 / 1.2 + 3.6737;

    /** mark is out of 20; grades and readings are by grade scale line path. */
    record Copy(boolean validated, double mark, double total, Map<String, Double> grades, Map<String, CopyReadings.Entry> readings) {}

    /** Validated copies only. kept (0 to 1) and gap (out of 20) are NaN without proposed grades. */
    record Marks(int validated, int toValidate, double mean, double median, double min, double max, double kept, double gap) {}

    ////////// FOOTPRINT, SINCE THE FIRST CALL //////////

    /** Adds a call to the saved totals. Called from the call thread. */
    static synchronized void addCall(String responseBody){
        TokenCount call = new TokenCount();
        call.addFrom(responseBody);
        UserData data = MainWindow.userData;
        if(data.aiSince.isEmpty()) data.aiSince = LocalDate.now().toString();
        data.aiCalls++;
        data.aiTokensSent += call.sent();
        data.aiTokensProduced += call.produced();
        if(Double.isNaN(call.kWh())) return; // Ollama and others do not give it
        data.aiMeasuredCalls++;
        data.aiKWh += call.kWh();
        data.aiKgCO2 += call.kgCO2();
    }

    static synchronized void addUse(){
        MainWindow.userData.aiUses++;
    }

    ////////// MARKS OF THE COPIES OF THE FILES TAB //////////

    static Marks marks(List<Copy> copies){
        List<Copy> validated = copies.stream().filter(Copy::validated).toList();
        double[] marks = validated.stream().mapToDouble(Copy::mark).sorted().toArray();
        int n = marks.length, proposed = 0, kept = 0, compared = 0;
        double gaps = 0;
        for(Copy copy : validated){
            double gap = 0;
            int lines = 0;
            for(Map.Entry<String, CopyReadings.Entry> reading : copy.readings().entrySet()){
                double ai = reading.getValue().grade();
                if(Double.isNaN(ai)) continue;
                Double last = copy.grades().get(reading.getKey());
                lines++;
                if(last != null && Math.abs(last - ai) < 1e-6) kept++;
                gap += (last == null ? 0 : last) - ai;
            }
            if(lines == 0) continue;
            proposed += lines;
            compared++;
            gaps += Math.abs(gap) / copy.total() * 20;
        }
        double mean = 0;
        for(double mark : marks) mean += mark / n;
        return new Marks(n, copies.size() - n, n == 0 ? Double.NaN : mean,
                n == 0 ? Double.NaN : (marks[(n - 1) / 2] + marks[n / 2]) / 2,
                n == 0 ? Double.NaN : marks[0], n == 0 ? Double.NaN : marks[n - 1],
                proposed == 0 ? Double.NaN : (double) kept / proposed, compared == 0 ? Double.NaN : gaps / compared);
    }

    /** Copies with grading help and a mark. */
    private static List<Copy> copies(){
        List<Copy> copies = new ArrayList<>();
        for(File file : MainWindow.filesTab.getOpenedFiles()){
            Map<String, CopyReadings.Entry> readings = CopyReadings.load(CopyReadings.fileFor(file));
            if(readings.isEmpty()) continue;
            try{
                Map<String, Double> grades = new HashMap<>();
                GradeElement root = null;
                for(Element element : Edition.simpleLoad(Edition.getEditFile(file))){
                    if(!(element instanceof GradeElement grade) || grade.getValue() == -1) continue;
                    if(grade.isRoot()) root = grade;
                    else grades.put(GradingAssistant.pathOf(grade), grade.getValue());
                }
                if(root == null || root.getTotal() <= 0) continue;
                copies.add(new Copy(!GradeValidation.isToValidate(file), root.getValue() / root.getTotal() * 20, root.getTotal(), grades, readings));
            }catch(Exception ignored){} // Broken edit file: left out
        }
        return copies;
    }

    ////////// DIALOG //////////

    public static void show(){
        if(MainWindow.mainScreen.hasDocument(false)) MainWindow.mainScreen.document.edition.save(false); // The marks are read from the edit files
        UserData data = MainWindow.userData;
        VBox box = new VBox(4);

        title(box, "aiGrading.report.grading");
        if(data.aiCalls == 0) line(box, TR.tr("aiGrading.report.noCall"));
        else line(box, TR.tr("aiGrading.report.since", LocalDate.parse(data.aiSince).format(DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG).withLocale(TR.locale)),
                number(data.aiUses, 0), number(data.aiCalls, 0)));

        title(box, "aiGrading.report.marks");
        Marks marks = marks(copies());
        line(box, TR.tr("aiGrading.report.validated", marks.validated(), marks.toValidate()));
        if(marks.validated() > 0){
            line(box, TR.tr("aiGrading.report.mean", number(marks.mean(), 1), number(marks.median(), 1), number(marks.min(), 1), number(marks.max(), 1)));
            if(!Double.isNaN(marks.kept())) line(box, TR.tr("aiGrading.report.kept", number(marks.kept() * 100, 0), number(marks.gap(), 1)));
        }

        if(data.aiCalls > 0){
            title(box, "aiGrading.report.footprint");
            line(box, TR.tr("aiGrading.report.tokens", TokenCount.shorten(data.aiTokensSent, TR.locale), TokenCount.shorten(data.aiTokensProduced, TR.locale)));
            if(data.aiMeasuredCalls == 0) line(box, TR.tr("aiGrading.report.notMeasured"));
            else{
                line(box, TR.tr("aiGrading.report.energy", readable(data.aiKWh * 1000, "Wh", TR.locale)));
                line(box, TR.tr("aiGrading.report.water", readable(data.aiKWh * WATER_L_PER_KWH, "L", TR.locale)));
                line(box, TR.tr("aiGrading.report.gas", readable(data.aiKgCO2 * 1000, "g CO2eq", TR.locale)));
                line(box, phone(data.aiKWh * 1000));
                if(data.aiMeasuredCalls < data.aiCalls) line(box, TR.tr("aiGrading.report.partial", number(data.aiMeasuredCalls, 0), number(data.aiCalls, 0)));
                line(box, TR.tr("aiGrading.report.source"));
            }
        }

        CustomAlert alert = new CustomAlert(Alert.AlertType.INFORMATION, TR.tr("aiGrading.report.title"), TR.tr("aiGrading.report.title"));
        alert.getDialogPane().setContent(box);
        alert.addOKButton(ButtonPosition.DEFAULT);
        alert.show();
    }

    private static void title(VBox box, String key){
        Label label = line(box, TR.tr(key));
        label.setStyle("-fx-font-weight: bold; -fx-padding: 8 0 0 0;");
    }

    private static Label line(VBox box, String text){
        Label label = new Label(text);
        label.setWrapText(true);
        label.setMaxWidth(520);
        label.setMinHeight(Region.USE_PREF_SIZE); // Otherwise the dialog may cut the text
        box.getChildren().add(label);
        return label;
    }

    private static String phone(double wattHours){
        double charges = wattHours / PHONE_WH;
        if(charges < 1) return TR.tr("aiGrading.report.phonePart", twoDigits(charges * 100, TR.locale));
        return TR.tr("aiGrading.report.phone", number(charges, 1));
    }

    private static String number(double value, int decimals){
        NumberFormat format = NumberFormat.getNumberInstance(TR.locale);
        format.setMaximumFractionDigits(decimals);
        return format.format(value);
    }

    /** "420 mg", "15 Wh", "1.2 kWh". */
    static String readable(double value, String unit, Locale locale){
        double rounded = value == 0 ? 0 : new BigDecimal(value).round(new MathContext(2)).doubleValue(); // 999.6 is 1 k
        if(rounded != 0 && rounded < 1) return twoDigits(value * 1000, locale) + " m" + unit;
        if(rounded >= 1000) return twoDigits(value / 1000, locale) + " k" + unit;
        return twoDigits(value, locale) + " " + unit;
    }

    private static String twoDigits(double value, Locale locale){
        NumberFormat format = NumberFormat.getNumberInstance(locale);
        format.setMaximumFractionDigits(10);
        return format.format(value == 0 ? 0 : new BigDecimal(value).round(new MathContext(2)));
    }
}
