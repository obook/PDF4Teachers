package fr.clementgre.pdf4teachers.ai;

import fr.clementgre.pdf4teachers.interfaces.windows.language.TR;
import org.yaml.snakeyaml.Yaml;

import java.text.NumberFormat;
import java.util.Locale;
import java.util.Map;

/** Tokens and footprint of the model calls of one job, as counted by the service. Filled from the call thread. */
class TokenCount {

    private long sent, produced;
    private double kWh = Double.NaN, kgCO2 = Double.NaN; // NaN until a call gives them
    private boolean unknown; // at least one answer came without its count

    /** responseBody: the JSON of a successful call. */
    synchronized void addFrom(String responseBody){
        Map<?, ?> usage;
        try{
            usage = (Map<?, ?>) ((Map<?, ?>) new Yaml().load(responseBody.replace('\t', ' '))).get("usage");
            long prompt = ((Number) usage.get("prompt_tokens")).longValue();
            long completion = ((Number) usage.get("completion_tokens")).longValue();
            sent += prompt;
            produced += completion;
        }catch(RuntimeException e){ // Optional field: a missing or odd count must not fail the grading
            unknown = true;
            return;
        }
        // toString: YAML reads the JSON number 2e-08 as a text
        if(usage.get("impacts") instanceof Map<?, ?> impacts && impacts.get("kWh") != null && impacts.get("kgCO2eq") != null){
            try{
                double energy = Double.parseDouble(impacts.get("kWh").toString());
                double gas = Double.parseDouble(impacts.get("kgCO2eq").toString());
                kWh = Double.isNaN(kWh) ? energy : kWh + energy;
                kgCO2 = Double.isNaN(kgCO2) ? gas : kgCO2 + gas;
            }catch(NumberFormatException ignored){}
        }
    }

    synchronized void add(TokenCount other){
        synchronized(other){
            sent += other.sent;
            produced += other.produced;
            unknown |= other.unknown;
        }
    }

    synchronized long sent(){
        return sent;
    }

    synchronized long produced(){
        return produced;
    }

    synchronized double kWh(){
        return kWh;
    }

    synchronized double kgCO2(){
        return kgCO2;
    }

    synchronized boolean isUnknown(){
        return unknown;
    }

    /** One line for the teacher, empty if no call succeeded. */
    synchronized String describe(){
        if(unknown) return TR.tr("aiGrading.tokens.unknown");
        if(sent + produced == 0) return "";
        return TR.tr("aiGrading.tokens", shorten(sent + produced, TR.locale), shorten(sent, TR.locale), shorten(produced, TR.locale));
    }

    /** "999", "12.4 k", "1.2 M". */
    static String shorten(long tokens, Locale locale){
        NumberFormat format = NumberFormat.getNumberInstance(locale);
        format.setMaximumFractionDigits(1);
        if(tokens < 1000) return format.format(tokens);
        if(tokens < 999_950) return format.format(tokens / 1e3) + " k"; // above, it would round to 1,000 k
        return format.format(tokens / 1e6) + " M";
    }
}
