package ps.qaryati.api.editorial.dashboard.api.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import ps.qaryati.api.shared.web.ApiLink;

import java.util.Map;

public record EditorDashboardResponse(long drafts, long pendingSubmissions,
                                      long approvedSubmissions, long rejectedSubmissions,
                                      long newVillageAssignments,
                                      @JsonProperty("_links") Map<String, ApiLink> links) {}
