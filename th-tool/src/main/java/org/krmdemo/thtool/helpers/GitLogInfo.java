package org.krmdemo.thtool.helpers;

import com.fasterxml.jackson.annotation.JsonIgnore;
import org.krmdemo.core.time.LinkedDateTimePartsMap;
import org.krmdemo.core.time.LinkedDateTimePartsMap.LinkedParts;

import java.util.Collection;
import java.util.SequencedMap;

import static org.krmdemo.core.text.MoreStrings.multiLine;

/**
 * This class represents a plain sequence of <b>{@code git}</b>-commits.
 */
public class GitLogInfo {

    private final SequencedMap<String, CommitInfo> commitsMap;
    private final SequencedMap<String, LinkedParts> linkedPartsMap;

    public GitLogInfo(SequencedMap<String, CommitInfo> commitsMap) {
        this.commitsMap = commitsMap;
        this.linkedPartsMap =
            LinkedDateTimePartsMap.createByEpochSecondsInt(
                commitsMap, CommitInfo::getCommitTime);
    }

    /**
     * Dump <b>{@code git}</b>-commits in a way similar to command-line statement:<pre>{code
     *      ...> git log --oneline}
     * </pre>
     *
     * @return the output of one-line formatted git-log as {@link String}
     */
    public String dumpOneLine() {
        return commitsMap.entrySet().stream()
            .map(entry -> String.format("|%s|%s: %s",
                linkedPartsMap.get(entry.getKey()).dumpLinked(),
                entry.getKey(),
                entry.getValue().getMessageShort()))
            .collect(multiLine());
    }

    /**
     * @return sequence of <b>{@code git}</b>-commits as {@link Collection Collection&lt;CommitInfo&gt;}
     */
    @JsonIgnore
    Collection<CommitInfo> commitsList() {
        return commitsMap.values();
    }

    /**
     * @param commitID <b>{@code git}</b>-commit ID (40-character SHA-1 hash)
     * @return information about <b>{@code git}</b>-commit as {@link CommitInfo}
     */
    public CommitInfo get(String commitID) {
        return commitsMap.get(commitID);
    }

    /**
     * @param commitID <b>{@code git}</b>-commit ID (40-character SHA-1 hash)
     * @return linked data-time-date-time parts as {@link LinkedParts}
     */
    public LinkedParts linkedParts(String commitID) {
        return linkedPartsMap.get(commitID);
    }

    /**
     * @param commitInfo an instance of {@link CommitInfo} to get {@link CommitInfo#commitID commitID}
     * @return linked data-time-date-time parts as {@link LinkedParts}
     */
    public LinkedParts linkedParts(CommitInfo commitInfo) {
        return linkedPartsMap.get(commitInfo.getCommitID());
    }

    @Override
    public String toString() {
        return dumpOneLine();
    }
}
