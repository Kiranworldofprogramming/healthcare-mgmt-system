package com.hcms.fs.ms.rag.privacy;

import static java.util.regex.Pattern.CASE_INSENSITIVE;
import static java.util.regex.Pattern.MULTILINE;
import static java.util.regex.Pattern.UNICODE_CASE;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Finds personal details by their shape, and by comparing with the hospital's own records. It removes a
 * little too much rather than too little. Names of people it does not know, without a title such as Mr or
 * Dr, are left to PrivacyReviewer.
 */
public class PersonalDataFilter {

    /** @param found how many of each kind were replaced */
    public record Result(String text, Map<PersonalData, Integer> found) {

        public boolean isClean() {
            return found.isEmpty();
        }

        public int count() {
            return found.values().stream().mapToInt(Integer::intValue).sum();
        }
    }

    /** @param group the part to replace, or 0 for everything that matched */
    private record Rule(PersonalData kind, Pattern pattern, int group, Predicate<String> confirm) {
    }

    private static final int ANY_CASE = CASE_INSENSITIVE | UNICODE_CASE;
    private static final Predicate<String> ALWAYS = text -> true;
    // What comes before an @. It starts only where such text starts, and never goes back, so that a very long
    // line in an uploaded file cannot keep the search busy for minutes.
    private static final String HANDLE = "(?<![\\p{L}\\p{N}._%+'-])[\\p{L}\\p{N}._%+'-]++";
    private static final String DIGIT = "[\\p{Nd}]";
    // Stops at a line end, and skips blanks that were left to fill in and text that was already replaced.
    private static final String REST_OF_LINE = "([\\p{L}\\p{Nd}#][^\\n]{3,200})";

    private static final List<Rule> RULES = List.of(
            rule(PersonalData.EMAIL, HANDLE + "@[\\p{L}\\p{N}-]+(?:\\.[\\p{L}\\p{N}-]+)+"),
            rule(PersonalData.EMAIL, HANDLE + "\\s*[\\[(]\\s*at\\s*[\\])]\\s*[\\p{L}\\p{N}-]+"
                    + "(?:\\s*(?:\\.|[\\[(]\\s*dot\\s*[\\])])\\s*[\\p{L}\\p{N}-]+)+"),
            rule(PersonalData.ONLINE_ID, HANDLE + "@\\p{L}{2,}"),
            rule(PersonalData.ONLINE_ID, "(?:https?://)?(?:www\\.)?(?:wa\\.me|t\\.me|linkedin\\.com"
                    + "|facebook\\.com"
                    + "|instagram\\.com|twitter\\.com|x\\.com)/\\S+"),

            // Numbers can continue on the next line, because the lines of a PDF are cut to fit the page.
            // ABHA has 14 digits and Aadhaar 12, where the first 8 are sometimes hidden.
            rule(PersonalData.GOVERNMENT_ID, "(?<!\\p{Nd})\\p{Nd}{2}[ \\n-]?\\p{Nd}{4}"
                    + "[ \\n-]?\\p{Nd}{4}[ \\n-]?\\p{Nd}{4}(?!\\p{Nd})", 0, 0,
                    PersonalDataFilter::isOneNumber),
            rule(PersonalData.GOVERNMENT_ID, "(?<!\\p{Nd})(?:\\p{Nd}{4}|[xX*]{4})[ \\n-]?"
                    + "(?:\\p{Nd}{4}|[xX*]{4})[ \\n-]?\\p{Nd}{4}"
                    + "(?![ \\n-]?\\p{Nd})", 0, 0, PersonalDataFilter::isOneNumber),
            // PAN, passport, voter card and driving licence
            rule(PersonalData.GOVERNMENT_ID, "\\b(?:[A-Z]{5}\\d{4}[A-Z]|[A-PR-WY][1-9]\\d{6}|[A-Z]{3}\\d{7}"
                    + "|[A-Z]{2}[ \\n-]?\\d{2}[ \\n-]?(?:19|20)\\d{9})\\b", 0, 0, ALWAYS),
            rule(PersonalData.BANK, "(?<!\\p{Nd})\\p{Nd}(?:[ \\n-]?\\p{Nd}){12,18}(?!\\p{Nd})", 0, 0,
                    text -> isOneNumber(text) && isCardNumber(text)),
            rule(PersonalData.BANK, "\\b[A-Z]{4}0[A-Z0-9]{6}\\b", 0, 0, PersonalDataFilter::hasDigit),
            rule(PersonalData.BANK, "\\b(?:a/c|account)\\.? *(?:no|number)?\\b[ .:#-]*(\\d[\\d -]{6,20}\\d)", 1,
                    ANY_CASE, ALWAYS),
            rule(PersonalData.RECORD_NUMBER, "\\b(?:uhid|mrn|abha|aadhaar|pan|passport|(?:patient"
                    + "|employee|staff) *id"
                    + "|(?:mr|ipd?|opd?|admission|reg(?:istration|n)?|policy|insurance|licen[cs]e"
                    + "|claim|case|file)\\.? *"
                    + "(?:no|number|id))\\b[ .:#-]*([\\p{L}\\d][\\p{L}\\d/-]{3,30})", 1, ANY_CASE,
                    PersonalDataFilter::hasDigit),

            rule(PersonalData.PHONE, "\\b(?:phone|mobile|mob|tel|telephone|contact|whatsapp|fax|call"
                    + "|helpline)\\b"
                    + "[^\\p{Nd}\\n]{0,20}(\\+?\\(?" + DIGIT + "[\\p{Nd} ()./-]{5,18}" + DIGIT + ")", 1, ANY_CASE, ALWAYS),
            rule(PersonalData.PHONE, "(?<![\\p{Nd}.,])(?:\\+?\\p{Nd}{1,4}[ .\\n-]?)?"
                    + "(?:\\(?\\p{Nd}{2,5}\\)?[ .\\n-]?)?"
                    + "\\p{Nd}{3,5}[ .\\n-]?\\p{Nd}{4,5}(?![\\p{Nd}]|[.,]\\p{Nd})", 0, 0, PersonalDataFilter::isPhone),

            rule(PersonalData.BIRTH_DATE, "(?:\\bd\\.? ?o\\.? ?b\\b\\.?|\\bdate of birth\\b"
                    + "|\\bbirth ?date\\b|\\bborn(?: on)?\\b)"
                    + "[ :.-]*(\\p{Nd}{1,4}[ ./-]+(?:\\p{Nd}{1,2}|\\p{L}{3,9})[ ,./-]+\\p{Nd}{2,4}"
                    + "|\\p{L}{3,9} +\\p{Nd}{1,2},? +\\p{Nd}{4})", 1, ANY_CASE, ALWAYS),

            rule(PersonalData.ADDRESS, "\\b(?:address|addr|residence)[ ]*[:=][ ]*" + REST_OF_LINE, 1, ANY_CASE, ALWAYS),
            rule(PersonalData.ADDRESS, "\\b(?:residing at|resident of|lives at|living at)[ ]+("
                    + "[^\\[\\n.;][^\\n.;]{4,150})", 1,
                    ANY_CASE, ALWAYS),
            rule(PersonalData.ADDRESS, "\\b(?:flat|(?:house|h|door|d|plot)\\.? ?(?:no|number))\\.? *"
                    + "[:#-]* *\\d[^\\n]{3,150}"),
            rule(PersonalData.ADDRESS, "\\b(?:pin|pin ?code|zip)\\b\\D{0,5}(\\p{Nd}{3} ?\\p{Nd}{3})"
                    + "(?!\\p{Nd})", 1,
                    ANY_CASE, ALWAYS),

            rule(PersonalData.NAME, "(?:\\b(?:patient(?:'s)?|full|father'?s|mother'?s|husband'?s"
                    + "|wife'?s|spouse'?s"
                    + "|guardian'?s|nominee'?s|attendant'?s) name|\\bname of (?:the )?(?:patient"
                    + "|guardian|nominee)"
                    + "|\\b(?:next of kin|contact person|signed by|prepared by|approved by"
                    + "|reviewed by|referred by)"
                    + "|^ *name)[ ]*[:=][ ]*(\\p{L}[^\\n,;|]{1,60})", 1, ANY_CASE | MULTILINE, ALWAYS),
            rule(PersonalData.NAME, "\\b(?:Mr|Mrs|Ms|Miss|Mx|Dr|Prof|Shri|Smt|Sri|Sister|Nurse|MR"
                    + "|MRS|MS|DR|PROF|SHRI|SMT)"
                    + "\\.? ?((?<=[. ])(?!Station|Unit|Manager|In\\b)\\p{Lu}[\\p{L}\\p{M}'-]*\\.?"
                    + "(?: \\p{Lu}[\\p{L}\\p{M}'-]*\\.?){0,3})", 1, 0, ALWAYS),
            rule(PersonalData.NAME, "(?<!\\p{L})(?:श्रीमती|श्री|सुश्री|डॉ\\.?|डॉक्टर) +("
                    + "[\\p{L}\\p{M}]+(?: [\\p{L}\\p{M}]+)?)",
                    1, 0, ALWAYS));

    private static final Pattern IDENTITY_LABEL = Pattern.compile(
            "\\b(?:patient(?:'s)? name|name of (?:the )?patient|uhid|mrn|patient id)[ ]*[:#.-]+[ ]*[\\p{L}\\p{Nd}\\[]",
            ANY_CASE);
    private static final Pattern RECORD_LABEL = Pattern.compile(
            "\\b(age|sex|gender|dob|date of birth|ward|bed(?: no)?|diagnosis|date of admission|admitted on"
                    + "|date of discharge|chief complaint|blood group)[ ./a-z]{0,8}[:][ ]*[\\p{L}\\p{Nd}\\[]",
            ANY_CASE);

    private final List<Rule> rules;

    /** Uses only the shape of the text. */
    public PersonalDataFilter() {
        this.rules = RULES;
    }

    /** Also removes the names and contact details of these people, however they are written. */
    public PersonalDataFilter(Collection<Person> people) {
        this.rules = new ArrayList<>();
        // Names go first, or removing "Dr. Asha" could leave the rest of "Dr. Asha Meera Rao" behind.
        addKnown(PersonalData.NAME, people.stream().map(Person::name).toList());
        addKnown(PersonalData.ADDRESS, people.stream().map(Person::address).toList());
        rules.addAll(RULES);
    }

    /** Replaces everything that it finds. Doing it again finds nothing more. */
    public Result clean(String text) {
        Map<PersonalData, Integer> found = new EnumMap<>(PersonalData.class);
        String current = normalise(text);
        for (Rule rule : rules) {
            current = replace(current, rule, found);
        }
        return new Result(current, found);
    }

    /** Replaces exact pieces of text that someone else found, whatever their capitals and spacing. */
    public static Result removeSnippets(String text, Collection<String> snippets) {
        Map<PersonalData, Integer> found = new EnumMap<>(PersonalData.class);
        String current = text;
        for (String snippet : snippets) {
            if (isSpecific(snippet)) {
                current = replace(current, new Rule(PersonalData.OTHER, literal(snippet), 0, ALWAYS), found);
            }
        }
        return new Result(current, found);
    }

    /** Whether this looks like one patient's report, admission form or similar, which should never be stored. */
    public static boolean looksLikePatientRecord(String text) {
        String plain = normalise(text);
        Matcher labels = RECORD_LABEL.matcher(plain);
        long different = labels.results().map(m -> m.group(1).toLowerCase()).distinct().count();
        return IDENTITY_LABEL.matcher(plain).find() && different >= 2;
    }

    /** Undoes tricks and accidents of formatting that would hide a detail, such as invisible characters. */
    static String normalise(String text) {
        return Normalizer.normalize(text, Normalizer.Form.NFKC)
                // Hindi needs some of these characters, so they stay next to its letters.
                .replaceAll("(?<![\\u0900-\\u097F])\\p{Cf}+(?![\\u0900-\\u097F])", "")
                .replaceAll("[‐‑‒–—−]", "-")
                .replace('’', '\'')
                .replaceAll("[\\h]+", " ")
                .replaceAll(" ?\\R ?", "\n");
    }

    private void addKnown(PersonalData kind, List<String> values) {
        String all = values.stream()
                .filter(PersonalDataFilter::isSpecific)
                .map(value -> flexible(normalise(value)))
                .distinct()
                // Longer ones first, so that a short name inside a long one does not win.
                .sorted((a, b) -> b.length() - a.length())
                .collect(Collectors.joining("|"));
        if (!all.isEmpty()) {
            rules.add(new Rule(kind, wholeWords(all), 0, ALWAYS));
        }
    }

    private static String replace(String text, Rule rule, Map<PersonalData, Integer> found) {
        Matcher matcher = rule.pattern().matcher(text);
        StringBuilder result = new StringBuilder();
        int from = 0;
        while (matcher.find()) {
            int group = rule.group();
            if (rule.confirm().test(matcher.group(group))) {
                result.append(text, from, matcher.start(group)).append(rule.kind().placeholder());
                from = matcher.end(group);
                found.merge(rule.kind(), 1, Integer::sum);
            }
        }
        return result.append(text, from, text.length()).toString();
    }

    private static Rule rule(PersonalData kind, String regex) {
        return rule(kind, regex, 0, ANY_CASE, ALWAYS);
    }

    private static Rule rule(PersonalData kind, String regex, int group, int flags, Predicate<String> confirm) {
        return new Rule(kind, Pattern.compile(regex, flags), group, confirm);
    }

    private static Pattern literal(String text) {
        return wholeWords(flexible(normalise(text)));
    }

    private static Pattern wholeWords(String regex) {
        return Pattern.compile("(?<![\\p{L}\\p{M}\\p{N}])(?:" + regex + ")(?![\\p{L}\\p{M}\\p{N}])", ANY_CASE);
    }

    /** Matches the words with any space or line break between them. */
    private static String flexible(String text) {
        return Pattern.compile("\\s+").splitAsStream(text.trim()).map(Pattern::quote)
                .collect(Collectors.joining("\\s+"));
    }

    /** Short or already replaced text would match too much. */
    private static boolean isSpecific(String text) {
        return text != null && text.trim().length() >= 4 && !PersonalData.isMissingFrom(text);
    }

    private static boolean hasDigit(String text) {
        return text.chars().anyMatch(Character::isDigit);
    }

    /** A number that is cut twice is more likely a column of a table. */
    private static boolean isOneNumber(String text) {
        return text.indexOf('\n') == text.lastIndexOf('\n');
    }

    private static boolean isPhone(String text) {
        long digits = text.chars().filter(Character::isDigit).count();
        return isOneNumber(text) && (digits >= 10 && digits <= 14 || digits >= 7 && text.startsWith("+"));
    }

    /** Card numbers end in a digit that checks the others, by the Luhn formula. */
    private static boolean isCardNumber(String text) {
        int[] digits = text.chars().filter(Character::isDigit).map(Character::getNumericValue).toArray();
        int sum = 0;
        for (int i = 0; i < digits.length; i++) {
            int digit = digits[digits.length - 1 - i];
            int weighted = i % 2 == 0 ? digit : digit * 2;
            sum += weighted > 9 ? weighted - 9 : weighted;
        }
        return sum % 10 == 0;
    }
}
