package com.hcms.fs.ms.ai.assistant;

import com.hcms.fs.ms.ai.drug.DrugLabels;
import com.hcms.fs.ms.ai.drug.DrugLabels.Label;
import com.hcms.fs.ms.ai.drug.DrugLabels.Topic;
import com.hcms.fs.ms.ai.drug.DrugLabels.UnavailableException;
import dev.langchain4j.agent.tool.P;
import dev.langchain4j.agent.tool.Tool;
import java.util.Optional;

/** Drug labels, for doctors and admins. Patients should ask their doctor or pharmacist instead. */
class DrugTools {

    private final DrugLabels labels;

    DrugTools(DrugLabels labels) {
        this.labels = labels;
    }

    @Tool("Read the official US (FDA) label of one medicine. Use this, and not your memory, for every question about "
            + "a medicine's uses, warnings, side effects or interactions. To check two medicines together, read "
            + "INTERACTIONS on both labels.")
    public String drugLabel(
            @P("Only the generic name, as used in the US: acetaminophen for paracetamol, albuterol for salbutamol. "
                    + "Never a brand name or anything about a patient. If you are not sure which ingredients a brand "
                    + "has, ask the person first")
            String genericName,
            Topic topic) {
        if (HospitalTools.isMissing(genericName, 80)) {
            return "The generic name must be 1 to 80 characters. Ask for it.";
        }
        Optional<Label> found;
        try {
            found = labels.find(genericName, topic);
        } catch (UnavailableException e) {
            return "Drug labels cannot be reached right now. Say so, and do not answer from memory.";
        }
        if (found.isEmpty()) {
            return "There is no US label for that generic name. Check the US spelling, or say that none was found. "
                    + "Do not answer from memory.";
        }
        Label label = found.get();
        StringBuilder answer = new StringBuilder("US label of %s by %s, dated %s. Active ingredients: %s. Source: %s\n"
                .formatted(label.medicine(), label.manufacturer(), label.updated(),
                        String.join(", ", label.activeIngredients()), label.source()));
        if (label.sections().isEmpty()) {
            answer.append("This label has no section about that. This does not mean that there is no risk.\n");
        }
        label.sections().forEach((name, text) -> answer.append("\n[").append(name).append("]\n").append(text).append('\n'));
        if (label.cut()) {
            answer.append("\nThe rest was too long and is missing. Tell the person to read the full label.\n");
        }
        return answer.append("\nIn your answer, name this label with its date and source link, and say that it is a US "
                + "label. Report only what it says. If it does not mention something, say that this does not prove "
                + "it is safe.").toString();
    }
}
