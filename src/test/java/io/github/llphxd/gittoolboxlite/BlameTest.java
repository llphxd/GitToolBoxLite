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
        assertNull(MenuActionsKt.configuredIssue("https://example.org/other C-3", rules));
        assertEquals("https://example.org/b/2", MenuActionsKt.configuredIssue("C-3 B-2 A-1", rules));
    }
}
