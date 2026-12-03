package ps.qaryati.api.editor.villagedraft.api;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import org.springframework.web.util.UriComponentsBuilder;
import ps.qaryati.api.editor.villagedraft.api.dto.*;
import ps.qaryati.api.editor.villagedraft.application.AssignedNewVillageQueryService.AssignedDraft;
import ps.qaryati.api.editor.villagedraft.application.ResubmissionLinkPolicy;
import ps.qaryati.api.shared.web.ApiLink;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;

import java.util.Objects;
import java.util.UUID;

/** Navigation for owned Admin assignments; no published village link is advertised. */
@Component
@RequiredArgsConstructor
public class AssignedNewVillageHypermediaAssembler
{
    private static final String LINKS = "_links";
    private static final String EDITOR_SEGMENT = "editor";
    private final ObjectMapper json;
    private final ResubmissionLinkPolicy resubmission;

    /** Adds assignment links and exposes submission when the proposed changes have citations. */
    public ObjectNode draft(UUID owner, VillageDraftResponse draft)
    {
        ObjectNode result = json.valueToTree(draft);
        ObjectNode links = resourceLinks(owner, draft.requestId(), draft.status(), draft.version(), true);
        if ("DRAFT".equals(draft.status()) && !draft.changes().isEmpty()
                && draft.changes().stream().allMatch(change -> !change.citations().isEmpty()))
        {
            link(links, "submit", path().path("/{id}/submit")
                    .buildAndExpand(draft.requestId()).toUriString(), "POST");
            link(links, "revisors", contextPath().pathSegment("api", "v1", EDITOR_SEGMENT, "revisors")
                    .toUriString(), "GET");
        }
        result.set(LINKS, links);
        return result;
    }

    /** Adds resource links to the assignments and pagination links to the collection. */
    public ObjectNode page(UUID owner, VillageDraftPageResponse page, VillageDraftSearchRequest search)
    {
        ObjectNode result = json.valueToTree(page);
        var content = result.withArray("content");
        for (int i = 0; i < page.content().size(); i++)
            ((ObjectNode) content.get(i)).set(LINKS,
                    resourceLinks(owner, page.content().get(i).requestId(), page.content().get(i).status(),
                            page.content().get(i).version(), false));
        ObjectNode links = json.createObjectNode();
        link(links, "self", pageUrl(page.page(), page.size(), search), "GET");
        if (page.page() > 0) link(links, "prev", pageUrl(page.page() - 1, page.size(), search), "GET");
        if (page.page() < 10000 && page.page() + 1 < page.totalPages())
            link(links, "next", pageUrl(page.page() + 1, page.size(), search), "GET");
        result.set(LINKS, links);
        return result;
    }

    /** Adds the original village suggestion evidence when it is available for the assignment. */
    public ObjectNode draft(UUID owner, AssignedDraft assignment)
    {
        ObjectNode result = draft(owner, assignment.draft());
        assignment.evidence().ifPresent(value -> result.set("suggestionEvidence", json.valueToTree(value)));
        return result;
    }

    /** Builds status-aware links for reading and editing an individual assignment. */
    private ObjectNode resourceLinks(UUID owner, UUID requestId, String status, long version, boolean detail)
    {
        ObjectNode links = json.createObjectNode();
        String self = path().path("/{id}").buildAndExpand(requestId).toUriString();
        link(links, "self", self, "GET");
        link(links, "update", self, "PATCH");
        if ("REJECTED".equals(status))
        {
            link(links, "review", contextPath().pathSegment("api", "v1", EDITOR_SEGMENT, "submissions",
                    requestId.toString(), "review").toUriString(), "GET");
            if (detail && resubmission.eligible(owner, requestId, version))
            {
                link(links, "resubmit", contextPath().pathSegment("api", "v1", EDITOR_SEGMENT, "submissions",
                        requestId.toString(), "resubmit").toUriString(), "POST");
                link(links, "revisors", contextPath().pathSegment("api", "v1", EDITOR_SEGMENT, "revisors")
                        .toUriString(), "GET");
            }
        }
        link(links, "assignments", path().toUriString(), "GET");
        return links;
    }

    /** Stores a link with its relation and HTTP method. */
    private void link(ObjectNode links, String relation, String href, String method)
    { links.set(relation, json.valueToTree(new ApiLink(href, method))); }

    /** Starts a relative URI builder at the application's servlet context. */
    private static UriComponentsBuilder contextPath()
    {
        String context = ServletUriComponentsBuilder.fromCurrentContextPath().build().getPath();
        return UriComponentsBuilder.fromPath(Objects.requireNonNullElse(context, ""));
    }

    /** Returns the common base path for new-village assignment links. */
    private static UriComponentsBuilder path()
    {
        return contextPath().pathSegment("api", "v1", EDITOR_SEGMENT, "new-village-assignments");
    }

    /** Builds a page link while retaining the village filter. */
    private static String pageUrl(int page, int size, VillageDraftSearchRequest search)
    {
        var uri = path().queryParam("page", page).queryParam("size", size);
        if (search.villageId() != null) uri.queryParam("villageId", search.villageId());
        return uri.build().toUriString();
    }
}
