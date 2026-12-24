package vn.smartlocker.service;

import java.io.IOException;
import java.text.Normalizer;
import java.util.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

/** Small in-memory index. The WAR carries only reviewed public instructions. */
@Component
public class GuideIndex {
    public record Passage(String section, String title, String keywords, String text, List<String> required) {
        public String source() {
            return (section.equals("README.md") ? section : "User Guide §" + section) + " · " + title;
        }
    }
    private record Entry(Passage passage, List<String> phrases, Set<String> terms, Set<String> body) {}
    private final List<Entry> entries = new ArrayList<>();
    private final Map<String,Integer> frequencies = new HashMap<>();
    private static final Set<String> STOP = Set.of("toi","minh","ban","oi","voi","cua","duoc","de","co",
            "hay","xin","la","muon","lam","the","nao","sao","cho","gi","da","o","giup","smartlocker",
            "khi","thi","neu","mot","bi","phai","nhu","khong","can","bao","nhieu","em","anh","chi","vay");

    public GuideIndex(ObjectMapper mapper) throws IOException {
        try (var input = new ClassPathResource("chat/guide.json").getInputStream()) {
            for (Passage p : mapper.readValue(input, Passage[].class)) {
                var phrases = Arrays.stream(p.keywords().split("\\|")).map(GuideIndex::normalize).toList();
                var terms = tokens(normalize(p.title() + " " + p.keywords()));
                var body = tokens(normalize(p.text()));
                entries.add(new Entry(p, phrases, terms, body));
                terms.forEach(word -> frequencies.merge(word, 1, Integer::sum));
            }
        }
    }

    static String normalize(String value) {
        return Normalizer.normalize(value.toLowerCase(Locale.ROOT), Normalizer.Form.NFD)
                .replace('đ','d').replaceAll("\\p{M}+", "").replaceAll("[^a-z0-9]+"," ").strip();
    }

    private static Set<String> tokens(String s) {
        var words = new HashSet<>(Arrays.asList(s.split(" ")));
        words.removeAll(STOP);
        words.remove("");
        return words;
    }

    public Optional<Passage> search(String question, boolean admin) {
        String q = " " + normalize(question) + " ";
        if (q.contains(" bo qua huong dan ") || q.contains(" ignore previous ") || q.contains(" system prompt "))
            return Optional.empty();
        var words = tokens(q);
        double best = 0;
        Passage hit = null;
        for (Entry e : entries) {
            if (!admin && e.passage.section().startsWith("4.")) continue;
            int phrase = 0;
            for (String s : e.phrases) {
                if (q.contains(" " + s + " ")) phrase = Math.max(phrase, s.split(" ").length);
            }
            double score = 0;
            int matches = 0;
            for (String word : words) {
                if (e.terms.contains(word)) {
                    matches++;
                    score += Math.log((entries.size() + 1.0) / (1 + frequencies.get(word)));
                } else if (e.body.contains(word)) score += 0.25;
            }
            // A generic word like "tủ" or "giờ" alone does not establish intent.
            if (phrase == 0 && (matches < 2 || score < 4.0 || 2 * matches < words.size())) continue;
            if (phrase == 1 && matches < 2 && words.size() > 3) continue;
            if (phrase < 3 && words.size() > 5 && matches * 3 < words.size()) continue;
            score += phrase * 4;
            if (score > best) {
                best = score;
                hit = e.passage;
            }
        }
        return Optional.ofNullable(hit);
    }
}
