package org.krmdemo.thtool.helpers;

import com.fasterxml.jackson.annotation.JsonGetter;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import org.krmdemo.core.time.LinkedDateTimeTripletMap;
import org.krmdemo.core.dump.DumpUtils;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.SequencedMap;

/**
 * This class represents the 2-level hierarchy of <b>{@code git}</b>-commits
 * based on sequences of INTERNAL-releases and PUBLIC-releases,
 * which are organized as <b>{@code git}</b>-tags to concrete specific commits.
 */
@JsonInclude(JsonInclude.Include.NON_EMPTY)
@JsonPropertyOrder({
    "current-snapshot-group",
    "current-minor-groups",
    "major-groups"
})
public class ReleaseCatalog extends GitLogInfo {

    private CommitGroupMajor currentMajor = new CommitGroupMajor();
    private final SequencedMap<VersionTag, CommitGroupMajor> majorGroupsMap = new LinkedHashMap<>();

    public ReleaseCatalog(SequencedMap<String, CommitInfo> commitsMap) {
        super(commitsMap);
        commitsMap.sequencedEntrySet().reversed().forEach(entry -> {
            VersionTag tag = entry.getValue().versionTag;
            String lastLine = currentMajor.lastLine();
            if (tag != null && tag.isValid() && !tag.isPublicRelease()
                    && lastLine != null && !lastLine.equals(tag.line())) {
                // a release of the next line: the previous line is complete (there are no separate public tags
                // any more - a public release promotes one of the internal releases of its line)
                CommitGroupMajor next = currentMajor.closeLine();
                majorGroupsMap.putFirst(currentMajor.versionTag(), currentMajor);
                currentMajor = next;
            }
            currentMajor.acceptCommit(entry.getValue());
            if (!currentMajor.isFinalized()) {
                return;
            }
            majorGroupsMap.putFirst(currentMajor.versionTag(), currentMajor);
            currentMajor = new CommitGroupMajor();
        });
    }

    @JsonIgnore
    public CommitGroupMinor getSnapshotGroup() {
        return currentMajor.currentMinor();
    }

    @JsonIgnore
    public LinkedDateTimeTripletMap.LinkedTriplet getSnapshotLinkedTriplet() {
        return getSnapshotGroup().isEmpty() ? null : linkedTriplet(getSnapshotGroup().finalCommit());
    }

    @JsonIgnore
    public String getSnapshotYearAndMonth() {
        return getSnapshotLinkedTriplet() == null ? null : getSnapshotLinkedTriplet().getYearAndMonth();
    }

    @JsonIgnore
    public String getSnapshotDayOfMonthAndWeek() {
        return getSnapshotLinkedTriplet() == null ? null : getSnapshotLinkedTriplet().getDayOfMonthAndWeek();
    }

    @JsonIgnore
    public String getSnapshotHoursMinutes() {
        return getSnapshotLinkedTriplet() == null ? null : getSnapshotLinkedTriplet().getHoursMinutes();
    }

    @JsonIgnore
    public CommitGroupMinor getFinalMinor() {
        return currentMajor.finalMinor();
    }

    @JsonIgnore
    public CommitGroupMajor getFinalMajor() {
        // the newest group that ends with a public release (a closed line ends with an internal one)
        return majorGroupsMap.values().stream()
            .filter(group -> group.versionTag() != null && group.versionTag().isPublicRelease())
            .findFirst()
            .orElse(majorGroupsMap.isEmpty() ? null : majorGroupsMap.firstEntry().getValue());
    }

    @JsonGetter("current-snapshot-group")
    public CommitGroupMinor current() {
        return currentMajor.current();
    }

    @JsonGetter("current-minor-groups")
    public Collection<CommitGroupMinor> getMinorGroups() {
        return currentMajor.getMinorGroups();
    }

    @JsonGetter("major-groups")
    public Collection<CommitGroupMajor> getMajorGroups() {
        return majorGroupsMap.values();
    }

    @Override
    public String toString() {
        return DumpUtils.dumpAsYamlTxt(this);
    }
}
