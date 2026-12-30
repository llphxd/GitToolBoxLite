package io.github.llphxd.gittoolboxlite;

import com.intellij.openapi.vcs.IssueNavigationLink;
import org.junit.Test;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

public class BlameTest {
    @Test
    public void parsesBlameAndManagesEditorCache() {
        ChecksKt.main(new String[0]);
    }

    @Test
    public void opensOnlyConfiguredHttpsIssuesInTextOrder() {
        var rules = List.of(new IssueNavigationLink("A-([0-9]+)", "https://example.org/a/$1"),
                new IssueNavigationLink("B-([0-9]+)", "https://example.org/b/$1"),
                new IssueNavigationLink("C-([0-9]+)", "http://example.org/c/$1"));
        assertNull(MenuActionsKt.issueUrl("https://example.org/other C-3", rules, () -> null));
        assertEquals("https://example.org/b/2", MenuActionsKt.issueUrl("C-3 B-2 A-1", rules, () -> null));
    }

    @Test
    public void ignoresIssueKeysInsideUrlsAndKeepsRulePriority() {
        var rules = List.of(new IssueNavigationLink("PROJ-([0-9]+)", "https://tracker.example/issues/$1"));
        var doc = "https://docs.example/PROJ-123";
        var expected = "https://tracker.example/issues/456";
        assertNull(MenuActionsKt.issueUrl(doc, rules, () -> null));
        assertNull(MenuActionsKt.issueUrl("İ HTTP://docs.example/PROJ-123", rules, () -> null));
        for (String text : List.of("See " + doc + " then fix PROJ-456", "PROJ-456 " + doc,
                "#42 https://example.org/a " + doc + " PROJ-456", "PROJ-456")) {
            assertEquals(expected, MenuActionsKt.issueUrl(text, rules, () -> {
                throw new AssertionError("Configured issues should not query origin");
            }));
        }
    }

    @Test
    public void skipsNumericFragmentsAndQueryValuesBeforeFallingBack() {
        var repo = new CommitLink("GitHub", "https://github.com/demo/repo");
        var rules = List.of(new IssueNavigationLink("PROJ-([0-9]+)", "https://tracker.example/issues/$1"));
        var urls = "https://docs.example/page-#123 https://docs.example?q=#234";
        assertNull(MenuActionsKt.issueUrl(urls, rules, () -> repo));
        assertNull(MenuActionsKt.issueUrl("https://docs.example/PROJ-123", rules, () -> repo));
        assertEquals(repo.getUrl() + "/issues/456",
                MenuActionsKt.issueUrl("https://docs.example/page-#123 then #456", List.of(), () -> repo));
        assertEquals(repo.getUrl() + "/issues/456",
                MenuActionsKt.issueUrl(urls + " https://docs.example/PROJ-1 then #456", rules, () -> repo));
    }
}
