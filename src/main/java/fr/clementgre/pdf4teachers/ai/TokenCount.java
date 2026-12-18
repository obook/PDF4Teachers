package fr.clementgre.pdf4teachers.ai;

import fr.clementgre.pdf4teachers.interfaces.windows.language.TR;
import org.yaml.snakeyaml.Yaml;

import java.text.NumberFormat;
import java.util.Map;

/** Tokens used by the model calls of one job, as counted by the service. Filled from the call thread. */
class TokenCount {

    private long sent, produced;
    private boolean unknown; // at least one answer came without its count

    /** responseBody: the JSON of a successful call. */
    synchronized void addFrom(String responseBody){
        try{
            Map<?, ?> usage = (Map<?, ?>) ((Map<?, ?>) new Yaml().load(responseBody.replace('\t', ' '))).get("usage");
            long prompt = ((Number) usage.get("prompt_tokens")).longValue();
            long completion = ((Number) usage.get("completion_tokens")).longValue();
            sent += prompt;
            produced += completion;
        }catch(RuntimeException e){ // Optional field: a missing or odd count must not fail the grading
            unknown = true;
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

    synchronized boolean isUnknown(){
        return unknown;
    }

    /** One line for the teacher, empty if no call succeeded. */
    synchronized String describe(){
        if(unknown) return TR.tr("aiGrading.tokens.unknown");
        if(sent + produced == 0) return "";
        NumberFormat format = NumberFormat.getIntegerInstance(TR.locale);
        return TR.tr("aiGrading.tokens", format.format(sent + produced), format.format(sent), format.format(produced));
    }
}
