package fr.clementgre.pdf4teachers.ai;

import fr.clementgre.pdf4teachers.document.editions.Edition;
import org.yaml.snakeyaml.DumperOptions;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;

/** What was read on a copy, by grade scale line path, kept in a file next to the copy's edit file. */
public final class CopyReadings {

    /** page is -1 when the position is unknown; top and bottom are fractions of the page height; remark and grade (NaN if none) are the AI's. */
    public record Entry(String text, int page, double top, double bottom, String remark, double grade) {}

    private CopyReadings(){}

    public static File fileFor(File pdf){
        return Edition.getSideFile(pdf, Edition.READINGS_EXTENSION);
    }

    public static void save(File file, Map<String, Entry> byPath) throws IOException {
        Map<String, Object> data = new TreeMap<>();
        byPath.forEach((path, e) -> {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("texte", e.text());
            item.put("page", e.page());
            item.put("haut", e.top());
            item.put("bas", e.bottom());
            item.put("remarque", e.remark());
            if(!Double.isNaN(e.grade())) item.put("note", e.grade());
            data.put(path, item);
        });
        DumperOptions options = new DumperOptions();
        options.setDefaultFlowStyle(DumperOptions.FlowStyle.AUTO);
        if(file.getParentFile() != null) Files.createDirectories(file.getParentFile().toPath());
        Files.writeString(file.toPath(), new Yaml(options).dump(data), StandardCharsets.UTF_8);
    }

    /** Empty if the file is missing or unreadable. */
    public static Map<String, Entry> load(File file){
        Map<String, Entry> result = new LinkedHashMap<>();
        try{
            Object root = new Yaml(new SafeConstructor(new LoaderOptions())).load(Files.readString(file.toPath(), StandardCharsets.UTF_8));
            if(!(root instanceof Map<?, ?> map)) return result;
            for(Map.Entry<?, ?> item : map.entrySet()){
                if(!(item.getValue() instanceof Map<?, ?> v)) continue;
                result.put(String.valueOf(item.getKey()), new Entry(String.valueOf(v.get("texte")),
                        ((Number) v.get("page")).intValue(), ((Number) v.get("haut")).doubleValue(), ((Number) v.get("bas")).doubleValue(),
                        v.get("remarque") == null ? "" : v.get("remarque").toString(), // Absent from the files of 1.4.4-edu.3, as the grade
                        v.get("note") instanceof Number grade ? grade.doubleValue() : Double.NaN));
            }
        }catch(IOException | RuntimeException e){
            result.clear();
        }
        return result;
    }
}
