package org.krmdemo.thtool.helpers;

import com.fasterxml.jackson.annotation.JsonGetter;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import org.krmdemo.core.dump.DumpUtils;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Objects;
import java.util.SequencedMap;
import java.util.function.Supplier;

@JsonInclude(JsonInclude.Include.NON_EMPTY)
@JsonPropertyOrder({
    "major-group-info",
    "final-minor-group",
    "minor-groups"
})
public class CommitGroupMajor {

    private final SequencedMap<VersionTag, CommitGroupMinor> minorGroupsMap = new LinkedHashMap<>();
    private CommitGroupMinor currentMinor;

    /** the last internal release of a line that was closed because the next line started (see {@link #closeLine()}) */
    private VersionTag lineTag;
    private final Supplier<CommitGroupMinor> minorGroupSupplier;

    public CommitGroupMajor(Supplier<CommitGroupMinor> minorGroupSupplier) {
        this.minorGroupSupplier = Objects.requireNonNull(minorGroupSupplier);
        this.currentMinor = this.minorGroupSupplier.get();
    }

    public CommitGroupMajor() {
        this(CommitGroupMinor::new);
    }

    void acceptCommit(CommitInfo commitInfo) {
        if (isFinalized()) {
            throw new IllegalStateException("major commit-group is already finalized !!!");
        }
        currentMinor().acceptCommit(commitInfo);
        if (currentMinor.isFinalized() && !currentMinor.versionTag().isPublicRelease()) {
            minorGroupsMap.putFirst(currentMinor.versionTag(), currentMinor());
            currentMinor = this.minorGroupSupplier.get();
        }
    }

    @JsonIgnore
    public boolean isEmpty() {
        return currentMinor().isEmpty() && minorGroupsMap.isEmpty();
    }

    @JsonIgnore
    public boolean isFinalized() {
        return versionTag() != null;
    }

    @JsonIgnore
    public VersionTag versionTag() {
        return lineTag != null ? lineTag : currentMinor().versionTag();
    }

    /**
     * @return the release line of the newest internal release in this group, or {@code null} if there is none yet
     */
    @JsonIgnore
    public String lastLine() {
        return minorGroupsMap.isEmpty() ? null : minorGroupsMap.firstEntry().getKey().line();
    }

    /**
     * Closes this group as a whole release line (like {@code 21.30.*}), because a commit of the next line has come.
     * The commits that are not released yet move to the returned group of the next line.
     *
     * @return a new group that continues with the unreleased commits
     */
    CommitGroupMajor closeLine() {
        if (minorGroupsMap.isEmpty()) {
            throw new IllegalStateException("there is no internal release to close the line with");
        }
        CommitGroupMajor next = new CommitGroupMajor(minorGroupSupplier);
        next.currentMinor = this.currentMinor;
        this.currentMinor = minorGroupSupplier.get();
        this.lineTag = minorGroupsMap.firstEntry().getKey();
        return next;
    }

    @JsonIgnore
    public CommitGroupMinor currentMinor() {
        return currentMinor;
    }

    @JsonIgnore
    public CommitGroupMinor finalMinor() {
        return minorGroupsMap.isEmpty() ? null : minorGroupsMap.firstEntry().getValue();
    }

    @JsonIgnore
    public String finalDateTimeStr() {
        return minorGroupsMap.isEmpty() ? null : finalMinor().finalDateTimeStr();
    }

    @JsonGetter("major-group-info")
    public String getGroupInfo() {
        if (isEmpty()) {
            return "empty current major group";
        } else if (isFinalized()) {
            return String.format("%s (finalized major group with %d finalized minor groups)",
                versionTag(),
                minorGroupsMap.size()
            );
        } else if (currentMinor().isEmpty() && !minorGroupsMap.isEmpty()) {
            return String.format("%s (current major group with all %d minor groups finalized)",
                versionTag(),
                minorGroupsMap.size()
            );
        } else if (!currentMinor().isEmpty() && minorGroupsMap.isEmpty()) {
            return String.format("%s (open current major group without any finalized minor groups)",
                versionTag()
            );
        } else {
            return String.format("%s (open current major group with %d minor groups finalized)",
                versionTag(),
                minorGroupsMap.size()
            );
        }
    }

    @JsonGetter("final-minor-group")
    public CommitGroupMinor current() {
        return currentMinor.isEmpty() ? null : currentMinor;
    }

    @JsonGetter("minor-groups")
    public Collection<CommitGroupMinor> getMinorGroups() {
        return minorGroupsMap.values();
    }

    @Override
    public String toString() {
        return DumpUtils.dumpAsYamlTxt(this);
    }
}
