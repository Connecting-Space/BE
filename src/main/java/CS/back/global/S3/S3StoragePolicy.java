package CS.back.global.S3;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/** QA에서는 object key와 public URL을 하나의 좁은 namespace로 제한한다. 비 QA 경로는 기존 AWS 형식을 보존한다. */
@Component
public class S3StoragePolicy {
    private final boolean qaScoped;
    private final String publicUrl;
    private final String namespacePrefix;

    @Autowired
    public S3StoragePolicy(
            @Value("${qa-e2e.enabled:false}") boolean qaE2e,
            @Value("${qa-e2e.s3.public-url:}") String publicUrl,
            @Value("${qa-e2e.s3.namespace-prefix:}") String namespacePrefix,
            @Value("${qa-mutation.enabled:false}") boolean qaMutation,
            @Value("${qa-mutation.s3.public-url:}") String mutationPublicUrl,
            @Value("${qa-mutation.s3.namespace-prefix:}") String mutationNamespacePrefix) {
        if (qaE2e && qaMutation) throw new IllegalStateException("qa-e2e and qa-mutation storage modes cannot be enabled together");
        this.qaScoped = qaE2e || qaMutation;
        this.publicUrl = stripTrailingSlash(qaMutation ? mutationPublicUrl : publicUrl);
        this.namespacePrefix = stripSlashes(qaMutation ? mutationNamespacePrefix : namespacePrefix);
        if (qaScoped && (!StringUtils.hasText(this.publicUrl) || !StringUtils.hasText(this.namespacePrefix))) {
            throw new IllegalStateException("QA S3 public URL 또는 namespace prefix가 비어 있습니다.");
        }
    }

    /** 기존 단위 테스트와 비 QA 동작 호환을 위한 생성자다. */
    public S3StoragePolicy(boolean qaScoped, String publicUrl, String namespacePrefix) { this(qaScoped, publicUrl, namespacePrefix, false, "", ""); }

    public boolean isQaE2e() { return qaScoped; }

    public String uploadKey(String suppliedKey) {
        String key = normalizeKey(suppliedKey);
        if (!qaScoped) return key;
        if (key.startsWith(namespacePrefix + "/")) return key;
        return namespacePrefix + "/" + key;
    }

    public String publicUrl(String key) {
        String normalized = normalizeKey(key);
        if (!qaScoped) return normalized;
        requireQaKey(normalized);
        return publicUrl + "/" + normalized;
    }

    public Optional<String> keyFromUrlOrKey(String value) {
        if (!StringUtils.hasText(value)) return Optional.empty();
        String trimmed = value.trim();
        if (!qaScoped) {
            int marker = trimmed.indexOf(".amazonaws.com/");
            return Optional.of(marker >= 0 ? trimmed.substring(marker + ".amazonaws.com/".length()) : trimmed);
        }
        if (trimmed.startsWith(publicUrl + "/")) {
            String key = normalizeKey(trimmed.substring(publicUrl.length() + 1));
            requireQaKey(key);
            return Optional.of(key);
        }
        if (!trimmed.contains("://")) {
            String key = normalizeKey(trimmed);
            requireQaKey(key);
            return Optional.of(key);
        }
        return Optional.empty();
    }

    public List<String> managedUrlsIn(String raw) {
        List<String> urls = new ArrayList<>();
        if (!StringUtils.hasText(raw)) return urls;
        String pattern = qaScoped
                ? java.util.regex.Pattern.quote(publicUrl) + "/[^\\s\"'<>]+"
                : "https://[^\\s\"'<>]+\\.amazonaws\\.com/[^\\s\"'<>]+";
        java.util.regex.Matcher matcher = java.util.regex.Pattern.compile(pattern).matcher(raw);
        while (matcher.find()) {
            String candidate = matcher.group();
            if (keyFromUrlOrKey(candidate).isPresent()) urls.add(candidate);
        }
        return urls;
    }

    private void requireQaKey(String key) {
        if (!key.startsWith(namespacePrefix + "/")) {
            throw new IllegalArgumentException("QA S3 namespace 밖 object key는 허용되지 않습니다.");
        }
    }

    private static String normalizeKey(String value) {
        String key = stripSlashes(value == null ? "" : value.trim().replace('\\', '/'));
        if (key.isBlank() || key.contains("../") || key.equals("..")) {
            throw new IllegalArgumentException("유효하지 않은 S3 object key입니다.");
        }
        return key;
    }
    private static String stripTrailingSlash(String value) { return value == null ? "" : value.replaceAll("/+$", ""); }
    private static String stripSlashes(String value) { return value == null ? "" : value.replaceAll("^/+|/+$", ""); }
}
