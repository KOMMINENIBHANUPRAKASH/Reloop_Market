package com.reloop.market.service;

import com.reloop.market.exception.BusinessRuleException;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

@Component
public class HazardousContentValidator {

    private static final List<String> PROHIBITED_TERMS = List.of(
        "hazardous",
        "toxic",
        "asbestos",
        "radioactive",
        "biomedical",
        "biohazard",
        "medical waste",
        "clinical waste",
        "explosive",
        "ammunition",
        "pesticide",
        "herbicide",
        "chemical waste",
        "battery acid",
        "sulfuric acid",
        "mercury",
        "lead paint",
        "cyanide",
        "flammable solvent",
        "pcb oil",
        "regulated waste",
        "infectious waste",
        "nuclear"
    );

    private static final List<Pattern> PROHIBITED_PATTERNS = PROHIBITED_TERMS.stream()
        .map(term -> Pattern.compile("(?i)\\b" + Pattern.quote(term) + "\\b"))
        .toList();

    public void validateNonHazardous(String... fields) {
        for (String value : fields) {
            if (value == null || value.isBlank()) {
                continue;
            }
            String lower = value.toLowerCase(Locale.ROOT);
            for (int i = 0; i < PROHIBITED_PATTERNS.size(); i++) {
                if (PROHIBITED_PATTERNS.get(i).matcher(lower).find()) {
                    throw new BusinessRuleException(
                        "Prohibited, hazardous, or legally controlled material cannot be listed on ReLoop Market (matched rule: '"
                            + PROHIBITED_TERMS.get(i) + "')"
                    );
                }
            }
        }
    }
}
