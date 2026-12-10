package tech.kayys.aqli.cli.commands;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import tech.kayys.aqli.cli.commands.audio.AudioRunOptions;
import tech.kayys.aqli.cli.commands.tts.TtsVoiceDiscoveryRunOptions;
import tech.kayys.aqli.onnx.runner.tts.moss.model.MossTtsModelLayout;
import tech.kayys.aqli.onnx.runner.tts.moss.voice.MossTtsVoiceCatalog;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/** Lists the MOSS voice catalog using CLI-owned filters and output formats. */
final class MossTtsVoiceCatalogCliHandler {

    private final boolean jsonMode;
    private final AudioRunOptions audioOptions;
    private final TtsVoiceDiscoveryRunOptions discoveryOptions;

    MossTtsVoiceCatalogCliHandler(
            boolean jsonMode,
            AudioRunOptions audioOptions,
            TtsVoiceDiscoveryRunOptions discoveryOptions) {
        this.jsonMode = jsonMode;
        this.audioOptions = Objects.requireNonNull(audioOptions, "audioOptions");
        this.discoveryOptions = Objects.requireNonNull(discoveryOptions, "discoveryOptions");
    }

    int printTtsVoices(String modelId, String finalLocalPath) {
        Optional<Path> ttsDir = MossTtsModelLayout.resolveDirectory(finalLocalPath, modelId);
        if (ttsDir.isEmpty()) {
            System.err.println("Error: --list-voices is only available for local MOSS TTS ONNX model directories.");
            System.err.println("Resolved model path: " + (finalLocalPath == null || finalLocalPath.isBlank()
                    ? "(none)"
                    : finalLocalPath));
            return 1;
        }

        Path manifestPath = ttsDir.get().resolve(MossTtsModelLayout.MANIFEST_FILE_NAME);
        try {
            JsonNode manifest = new ObjectMapper().readTree(manifestPath.toFile());
            JsonNode voices = manifest.path("builtin_voices");
            if (!voices.isArray() || voices.isEmpty()) {
                System.err.println("Error: MOSS TTS manifest does not include builtin voices: " + manifestPath);
                return 1;
            }

            TtsVoiceListFilter filter = ttsVoiceListFilter();
            List<JsonNode> matchedVoices = new ArrayList<>();
            for (JsonNode voice : voices) {
                if (MossTtsVoiceCatalog.matches(voice, filter.language(), filter.gender(), filter.terms())) {
                    matchedVoices.add(voice);
                }
            }

            if (jsonOutput()) {
                printTtsVoicesJson(ttsDir.get(), filter, voices, matchedVoices);
                return 0;
            }

            System.out.println("TTS voices for: " + ttsDir.get().toAbsolutePath());
            if (filter.hasFilters()) {
                System.out.println("Filter: " + filter.describe());
                System.out.println("Matched: " + matchedVoices.size() + "/" + voices.size());
            }
            System.out.println();
            if (matchedVoices.isEmpty()) {
                System.out.println("No voices matched this filter.");
            } else {
                System.out.printf("%-7s %-12s %-8s %-11s %-18s %s%n",
                        "DEFAULT", "VOICE", "LANG", "GENDER", "GROUP", "DISPLAY NAME");
                System.out.println("------------------------------------------------------------------------------------------");
                for (JsonNode voice : matchedVoices) {
                    System.out.printf("%-7s %-12s %-8s %-11s %-18s %s%n",
                            voice == voices.get(0) ? "*" : "",
                            MossTtsVoiceCatalog.voiceId(voice),
                            MossTtsVoiceCatalog.languageLabel(voice),
                            MossTtsVoiceCatalog.genderLabel(voice),
                            truncateDisplay(MossTtsVoiceCatalog.group(voice), 18),
                            MossTtsVoiceCatalog.displayName(voice));
                }
            }
            System.out.println();
            System.out.println("Use one of the VOICE values with --voice, for example: --voice Junhao");
            System.out.println("Omit --voice, or use --voice auto, to pick a voice from the prompt language.");
            System.out.println("Language aliases are supported too: --voice en, --voice jp, --voice zh.");
            System.out.println("You can combine language and gender, for example: --voice en-female or --voice jp female.");
            System.out.println("Use --voice default for the first preset, or a unique display-name part such as --voice bitter.");
            System.out.println("Filter this table with --voice-search, --voice-lang, --voice-gender, or --voice.");
            return 0;
        } catch (Exception e) {
            System.err.println("Error: Failed to read MOSS TTS voices: " + e.getMessage());
            return 1;
        }
    }

    private boolean jsonOutput() {
        return jsonMode || discoveryOptions.listVoicesJson();
    }

    private void printTtsVoicesJson(
            Path ttsDir,
            TtsVoiceListFilter filter,
            JsonNode voices,
            List<JsonNode> matchedVoices) throws Exception {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("type", "moss_tts_voices");
        payload.put("model_path", ttsDir.toAbsolutePath().normalize().toString());
        payload.put("total", voices.size());
        payload.put("matched", matchedVoices.size());
        payload.put("default_voice", voices.isEmpty() ? null : MossTtsVoiceCatalog.voiceId(voices.get(0)));
        payload.put("filter", ttsVoiceFilterJson(filter));

        List<Map<String, Object>> voiceItems = new ArrayList<>();
        for (JsonNode voice : matchedVoices) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("default", voice.equals(voices.get(0)));
            item.put("voice", MossTtsVoiceCatalog.voiceId(voice));
            item.put("language", MossTtsVoiceCatalog.languageLabel(voice));
            item.put("gender", MossTtsVoiceCatalog.genderLabel(voice));
            item.put("group", MossTtsVoiceCatalog.group(voice));
            item.put("display_name", MossTtsVoiceCatalog.displayName(voice));
            item.put("selector", MossTtsVoiceCatalog.selectorExample(voice));
            voiceItems.add(item);
        }
        payload.put("voices", voiceItems);
        payload.put("examples", List.of(
                "--voice " + (voices.isEmpty() ? "Junhao" : MossTtsVoiceCatalog.voiceId(voices.get(0))),
                "--voice en",
                "--voice jp female",
                "--voice-search bitter"));
        System.out.println(new ObjectMapper().writerWithDefaultPrettyPrinter().writeValueAsString(payload));
    }

    private Map<String, Object> ttsVoiceFilterJson(TtsVoiceListFilter filter) {
        Map<String, Object> value = new LinkedHashMap<>();
        value.put("active", filter != null && filter.hasFilters());
        value.put("language", filter == null ? null : filter.language());
        value.put("gender", filter == null ? null : filter.gender());
        value.put("terms", filter == null ? List.of() : filter.terms());
        value.put("description", filter == null ? "(none)" : filter.describe());
        return value;
    }

    private TtsVoiceListFilter ttsVoiceListFilter() {
        String language = MossTtsVoiceCatalog.normalizeLanguageFilter(audioOptions.voiceLanguage());
        String gender = MossTtsVoiceCatalog.normalizeGenderFilter(audioOptions.voiceGender());
        List<String> terms = new ArrayList<>();

        if (audioOptions.voiceGender() != null && !audioOptions.voiceGender().isBlank() && gender == null) {
            terms.addAll(MossTtsVoiceCatalog.filterTerms(audioOptions.voiceGender()));
        }

        String selectorText = discoveryOptions.voiceSearch() != null && !discoveryOptions.voiceSearch().isBlank()
                ? discoveryOptions.voiceSearch()
                : audioOptions.voice();
        for (String term : MossTtsVoiceCatalog.filterTerms(selectorText)) {
            String termLanguage = MossTtsVoiceCatalog.normalizeLanguageFilter(term);
            if (termLanguage != null) {
                language = termLanguage;
                continue;
            }
            String termGender = MossTtsVoiceCatalog.normalizeGenderFilter(term);
            if (termGender != null) {
                gender = termGender;
                continue;
            }
            if (!Set.of("auto", "any", "all").contains(term)) {
                terms.add(term);
            }
        }

        return new TtsVoiceListFilter(language, gender, List.copyOf(terms));
    }

    private static String truncateDisplay(String value, int maxLength) {
        if (value == null) {
            return "";
        }
        if (value.length() <= maxLength) {
            return value;
        }
        return value.substring(0, Math.max(0, maxLength - 3)) + "...";
    }

    private record TtsVoiceListFilter(String language, String gender, List<String> terms) {
        private boolean hasFilters() {
            return (language != null && !language.isBlank())
                    || (gender != null && !gender.isBlank())
                    || (terms != null && !terms.isEmpty());
        }

        private String describe() {
            List<String> parts = new ArrayList<>();
            if (language != null && !language.isBlank()) {
                parts.add("lang=" + language);
            }
            if (gender != null && !gender.isBlank()) {
                parts.add("gender=" + gender);
            }
            if (terms != null && !terms.isEmpty()) {
                parts.add("terms=" + String.join(",", terms));
            }
            return parts.isEmpty() ? "(all voices)" : String.join(", ", parts);
        }
    }
}
