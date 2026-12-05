package io.picstr.app.controller;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Collections;
import java.util.Map;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.thymeleaf.context.Context;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver;
import org.thymeleaf.templateresolver.StringTemplateResolver;

class PaginationFragmentTest {

    private static final SpringTemplateEngine ENGINE = engine();

    private static SpringTemplateEngine engine() {
        var files = new ClassLoaderTemplateResolver();
        files.setPrefix("templates/");
        files.setSuffix(".html");
        files.setCheckExistence(true);
        files.setOrder(1);
        var strings = new StringTemplateResolver();
        strings.setOrder(2);
        var engine = new SpringTemplateEngine();
        engine.addTemplateResolver(files);
        engine.addTemplateResolver(strings);
        return engine;
    }

    /** Renders the fragment and returns the visible page items, e.g. "1 … 5 6 7 … 10". */
    private static String render(int current, int totalPages, String baseUrl) {
        var page = new PageImpl<>(Collections.nCopies(1, "x"), PageRequest.of(current, 1), totalPages);
        // absolute base URL: a non-web context cannot build context-relative links
        var ctx = new Context(null, Map.of("pageData", page, "pageBaseUrl", baseUrl));
        return ENGINE.process("<div th:replace=\"~{fragments/pagination :: pagination(${pageData}, 1)}\"></div>", ctx);
    }

    private static String items(String html) {
        var m = Pattern.compile("class=\"page-link\"[^>]*>([^<]+)<").matcher(html);
        var sb = new StringBuilder();
        while (m.find()) {
            var t = m.group(1).replace("&hellip;", "…");
            if (!t.equals("&laquo;") && !t.equals("&raquo;")) sb.append(sb.isEmpty() ? "" : " ").append(t);
        }
        return sb.toString();
    }

    @Test
    void hiddenForSinglePage() {
        assertThat(render(0, 1, "http://x/tags?")).doesNotContain("pagination");
    }

    @Test
    void windowsAroundCurrentPage() {
        assertThat(items(render(0, 10, "http://x/tags?"))).isEqualTo("1 2 … 10");
        assertThat(items(render(4, 10, "http://x/tags?"))).isEqualTo("1 … 4 5 6 … 10");
        assertThat(items(render(9, 10, "http://x/tags?"))).isEqualTo("1 … 9 10");
    }

    @Test
    void neverUsesEllipsisForASinglePage() {
        assertThat(items(render(3, 10, "http://x/tags?"))).isEqualTo("1 2 3 4 5 … 10");
        assertThat(items(render(6, 10, "http://x/tags?"))).isEqualTo("1 … 6 7 8 9 10");
    }

    @Test
    void keepsFilterParametersAndMarksCurrentPage() {
        var html = render(1, 3, "http://x/photos?q=cat&");
        assertThat(html).contains("href=\"http://x/photos?q=cat&amp;page=2&amp;size=1\"");
        assertThat(html).containsPattern("aria-current=\"page\"[^>]*>2<");
    }
}
