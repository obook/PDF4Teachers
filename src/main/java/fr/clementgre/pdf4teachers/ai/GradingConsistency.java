package fr.clementgre.pdf4teachers.ai;

import fr.clementgre.pdf4teachers.document.editions.Edition;
import fr.clementgre.pdf4teachers.document.editions.elements.Element;
import fr.clementgre.pdf4teachers.document.editions.elements.GradeElement;
import fr.clementgre.pdf4teachers.interfaces.windows.MainWindow;
import fr.clementgre.pdf4teachers.interfaces.windows.language.TR;
import fr.clementgre.pdf4teachers.utils.dialogs.alerts.ButtonPosition;
import fr.clementgre.pdf4teachers.utils.dialogs.alerts.CustomAlert;
import javafx.scene.control.Alert;
import javafx.scene.control.TextArea;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Lists the same answer, or the same AI remark, graded differently on the same line of several copies. Changes nothing. */
public class GradingConsistency {

    /** grades and readings by grade scale line path. */
    record Copy(String name, Map<String, Double> grades, Map<String, CopyReadings.Entry> readings) {}

    /** sameAnswer: text is an answer read on the copies, else a remark. */
    record Gap(String path, boolean sameAnswer, String text, TreeMap<Double, List<String>> copiesByGrade) {}

    static List<Gap> find(List<Copy> copies){
        List<Gap> gaps = new ArrayList<>(find(copies, true, CopyReadings.Entry::text));
        gaps.addAll(find(copies, false, CopyReadings.Entry::remark));
        return gaps;
    }

    private static List<Gap> find(List<Copy> copies, boolean sameAnswer, Function<CopyReadings.Entry, String> textOf){
        Map<List<String>, Gap> groups = new LinkedHashMap<>();
        for(Copy copy : copies){
            copy.readings().forEach((path, entry) -> {
                Double grade = copy.grades().get(path);
                String key = normalize(textOf.apply(entry));
                if(grade == null || key.isEmpty()) return;
                groups.computeIfAbsent(List.of(path, key), k -> new Gap(path, sameAnswer, textOf.apply(entry).strip(), new TreeMap<>()))
                        .copiesByGrade().computeIfAbsent(grade, g -> new ArrayList<>()).add(copy.name());
            });
        }
        return groups.values().stream().filter(gap -> gap.copiesByGrade().size() > 1).toList();
    }

    /** Case, spaces and a final dot do not make another answer. */
    private static String normalize(String text){
        return text.strip().replaceAll("\\s+", " ").replaceAll("\\s*\\.$", "").toLowerCase(Locale.ROOT);
    }

    /** Compares the graded copies of the open copy's folder, from the Files tab. */
    static void show(){
        if(!MainWindow.mainScreen.hasDocument(true)) return;
        MainWindow.mainScreen.document.edition.save(false); // The grades are read from the edit files
        File folder = MainWindow.mainScreen.document.getFile().getParentFile();
        List<Copy> copies = new ArrayList<>();
        List<String> unreadable = new ArrayList<>();
        for(File file : MainWindow.filesTab.getOpenedFiles()){
            if(!folder.equals(file.getParentFile())) continue;
            Map<String, CopyReadings.Entry> readings = CopyReadings.load(CopyReadings.fileFor(file));
            if(readings.isEmpty()) continue; // No grading help on this copy
            try{
                copies.add(new Copy(file.getName(), grades(file), readings));
            }catch(Exception e){
                unreadable.add(file.getName());
            }
        }
        List<Gap> gaps = find(copies);
        String header = gaps.isEmpty() ? TR.tr("aiGrading.consistency.none", copies.size()) : TR.tr("aiGrading.consistency.header", gaps.size(), copies.size());
        CustomAlert alert = new CustomAlert(Alert.AlertType.INFORMATION, TR.tr("aiGrading.consistency.title"), header,
                unreadable.isEmpty() ? null : TR.tr("aiGrading.consistency.unreadable", String.join(", ", unreadable)));
        if(!gaps.isEmpty()){
            String report = gaps.stream().map(GradingConsistency::describe).collect(Collectors.joining("\n\n"));
            if(!unreadable.isEmpty()) report += "\n\n" + TR.tr("aiGrading.consistency.unreadable", String.join(", ", unreadable));
            TextArea area = new TextArea(report);
            area.setEditable(false);
            area.setWrapText(true);
            area.setPrefSize(600, 400);
            alert.getDialogPane().setContent(area);
        }
        alert.addOKButton(ButtonPosition.DEFAULT);
        alert.show();
    }

    private static Map<String, Double> grades(File pdf) throws Exception {
        Map<String, Double> grades = new HashMap<>();
        for(Element element : Edition.simpleLoad(Edition.getEditFile(pdf))){
            if(element instanceof GradeElement grade && grade.getValue() != -1) grades.put(GradingAssistant.pathOf(grade), grade.getValue());
        }
        return grades;
    }

    private static String describe(Gap gap){
        return TR.tr(gap.sameAnswer() ? "aiGrading.consistency.sameAnswer" : "aiGrading.consistency.sameRemark", gap.path(), gap.text())
                + gap.copiesByGrade().entrySet().stream()
                .map(entry -> "\n    " + MainWindow.gradesDigFormat.format(entry.getKey()) + TR.getColons() + " " + String.join(", ", entry.getValue()))
                .collect(Collectors.joining());
    }
}
