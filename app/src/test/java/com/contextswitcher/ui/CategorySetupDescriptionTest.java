package com.contextswitcher.ui;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static org.assertj.core.api.Assertions.assertThat;

/// The setup prompt of a category created from a repository URL: the
/// repository type's clone clause and the optional first message.
// [utest->dsn~category-from-url~5]
class CategorySetupDescriptionTest {

    private static final String URL = "https://github.com/Gram21/SaiLoR";

    @Test
    void plainCloneWithoutExtras() {
        String description = MainWindow.categorySetupDescription(URL, "sailor",
                "/data/koppor/sailor-workspaces", RepoType.WRITE_ACCESS, null, null);
        assertThat(description).contains("Clone the repository into the subdirectory sailor")
                .doesNotContain("fork", "After setting things up");
    }

    @Test
    void forkTypeClonesTheForkInstead() {
        String description = MainWindow.categorySetupDescription(URL, "sailor",
                "/data/koppor/sailor-workspaces", RepoType.FORK_PR_UPSTREAM, null, "  ");
        assertThat(description).contains("Fork the repository", "gh repo fork --clone",
                        "subdirectory sailor")
                .doesNotContain("After setting things up");
    }

    @Test
    void firstMessageIsAppended() {
        String description = MainWindow.categorySetupDescription(URL, "sailor",
                "/data/koppor/sailor-workspaces", RepoType.ORIGIN_ONLY, null, " Then run the tests. ");
        assertThat(description).endsWith("After setting things up, please do the following: "
                + "Then run the tests.");
    }

    /// The description points at the template the prompt appends, so the two
    /// halves have to keep referring to the same thing.
    // [utest->dsn~claude-md-templates~1]
    @ParameterizedTest
    @EnumSource(RepoType.class)
    void everyTypeShipsATemplateTheDescriptionPointsAt(RepoType type) {
        String description = MainWindow.categorySetupDescription(URL, "sailor",
                "/data/koppor/sailor-workspaces", type, "my-agent", null);
        assertThat(description).contains("template at the end of this prompt", "<placeholder>");
        assertThat(type.template())
                .contains("-workspaces layout and workflow", "<YYYY-MM-DD>-<slug>", "<project>");
    }

    // [utest->dsn~agent-fork-repo-type~2]
    @Test
    void theAgentForksToItsOwnAccountAfterCheckingIt() {
        String description = MainWindow.categorySetupDescription(URL, "sailor",
                "/data/koppor/sailor-workspaces", RepoType.AGENT_FORK_PR_UPSTREAM, "my-agent", null);
        assertThat(description).contains("prints my-agent", "stop and tell me",
                        "gh repo fork --clone", "subdirectory sailor", "`upstream` remote")
                .doesNotContain("your own GitHub account");
        assertThat(RepoType.AGENT_FORK_PR_UPSTREAM.template("my-agent"))
                .contains("git@github.com:my-agent/<project>.git", "--head my-agent:<branch>",
                        "gh pr create --draft", "Co-authored-by")
                .doesNotContain("<agent>");
    }

    // [utest->dsn~agent-fork-repo-type~2]
    @Test
    void theAgentForkIsProposedOnlyWithAnAccount() {
        assertThat(RepoType.offered(null)).doesNotContain(RepoType.AGENT_FORK_PR_UPSTREAM).hasSize(4);
        assertThat(RepoType.proposed(null)).isEqualTo(RepoType.WRITE_ACCESS);
        assertThat(RepoType.offered("my-agent")).containsExactly(RepoType.values());
        assertThat(RepoType.proposed("my-agent")).isEqualTo(RepoType.AGENT_FORK_PR_UPSTREAM);
    }

    // [utest->dsn~category-from-folder~3]
    @Test
    void aFolderIsNeitherClonedNorMadeARepository() {
        String description = MainWindow.folderSetupDescription("C:\\paper", "paper", "Fix the intro");
        assertThat(description).contains("C:\\paper").contains("do not run git init")
                .doesNotContain("Clone").endsWith("please do the following: Fix the intro");
        assertThat(RepoType.localFolderTemplate()).contains("No git and no remote");
    }
}
