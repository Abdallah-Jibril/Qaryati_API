package ps.qaryati.api.editor.villagedraft.api;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import org.springframework.web.util.UriComponentsBuilder;
import ps.qaryati.api.editor.villagedraft.api.dto.*;
import ps.qaryati.api.editor.villagedraft.application.DraftLinkPolicy;
import ps.qaryati.api.editor.villagedraft.application.DraftLinkPolicy.Access;
import ps.qaryati.api.editor.villagedraft.application.ResubmissionLinkPolicy;
import ps.qaryati.api.shared.web.ApiLink;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;
import java.util.*;

/** Adds HTTP metadata only after the controller's authorization and service checks.
 * Original DTOs (including audit snapshots) remain unchanged.
 */
@Component
@RequiredArgsConstructor
public class DraftHypermediaAssembler
{
    private static final String DRAFTS = "/api/v1/editor/drafts";
    private static final String LINKS = "_links";
    private final ObjectMapper json;
    private final DraftLinkPolicy policy;
    private final ResubmissionLinkPolicy resubmission;

    /**
     * Adds action links permitted by the current draft version and ownership to the detail response.
     *
     * @param owner the editor who owns the request
     * @param draft the draft supplied to this operation
     * @return the resulting object node
     */
    public ObjectNode draft(UUID owner, VillageDraftResponse draft)
    {
        ObjectNode result = json.valueToTree(draft);
        var access = policy.load(owner, List.of(draft.requestId())).get(draft.requestId());
        result.set(LINKS, links(owner, draft.requestId(), draft.villageId(), draft.version(), access, true));
        boolean editable = access != null && access.editable(draft.villageId(), draft.version());
        var changes = result.withArray("changes");
        for (int i = 0; i < draft.changes().size(); i++)
        {
            UUID changeId = draft.changes().get(i).changeId();
            ObjectNode changeLinks = json.createObjectNode();
            if (editable && !access.appliedChanges().contains(changeId))
                link(changeLinks, "removeChange", path(DRAFTS + "/{requestId}/changes/{changeId}")
                        .queryParam("expectedVersion", draft.version())
                        .buildAndExpand(draft.requestId(), changeId).toUriString(), "DELETE");
            ((ObjectNode) changes.get(i)).set(LINKS, changeLinks);
        }
        return result;
    }

    /**
     * Adds navigation for the current page and eligible editor actions for each returned draft.
     *
     * @param owner the editor who owns the request
     * @param page the zero-based page index
     * @param search the filters and pagination selected by the caller
     * @return the resulting object node
     */
    public ObjectNode page(UUID owner, VillageDraftPageResponse page, VillageDraftSearchRequest search)
    {
        ObjectNode result = json.valueToTree(page);
        var ids = page.content().stream().map(VillageDraftSummaryResponse::requestId).toList();
        var availability = policy.load(owner, ids);
        var content = result.withArray("content");
        for (int i = 0; i < page.content().size(); i++)
        {
            var draft = page.content().get(i);
            ((ObjectNode) content.get(i)).set(LINKS, links(owner, draft.requestId(), draft.villageId(),
                    draft.version(), availability.get(draft.requestId()), false));
        }
        ObjectNode navigation = json.createObjectNode();
        link(navigation, "self", pageUrl(page.page(), page.size(), search), "GET");
        if (page.page() > 0)
            link(navigation, "prev", pageUrl(page.page() - 1, page.size(), search), "GET");
        // The existing query contract limits page to 10000.
        if (page.page() < 10000 && page.page() + 1 < page.totalPages())
            link(navigation, "next", pageUrl(page.page() + 1, page.size(), search), "GET");
        result.set(LINKS, navigation);
        return result;
    }

    /**
     * Builds the drafts link used by the draft hypermedia response.
     *
     * @return the applicable relative navigation link or links
     */
    public static ApiLink draftsLink()
    {
        return new ApiLink(path(DRAFTS).build().toUriString(), "GET");
    }

    /**
     * Builds navigation links for the draft hypermedia response.
     *
     * @param requestId the content request ID
     * @param villageId the village ID
     * @param version the record version used for optimistic concurrency
     * @param owner authenticated editor used to check resubmission eligibility
     * @param access current draft access and state
     * @param detail whether links are for an individual draft rather than a collection row
     * @return the resulting object node
     */
    private ObjectNode links(UUID owner, UUID requestId, UUID villageId, long version, Access access, boolean detail)
    {
        ObjectNode links = json.createObjectNode();
        if (access == null) return links;
        link(links, "self", path(DRAFTS + "/{id}").buildAndExpand(requestId).toUriString(), "GET");
        link(links, "drafts", path(DRAFTS).toUriString(), "GET");
        if (access.version() == version && "REJECTED".equals(access.status()))
        {
            link(links, "review", path("/api/v1/editor/submissions/{id}/review")
                    .buildAndExpand(requestId).toUriString(), "GET");
            if (detail && resubmission.eligible(owner, requestId, version))
            {
                link(links, "resubmit", path("/api/v1/editor/submissions/{id}/resubmit")
                        .buildAndExpand(requestId).toUriString(), "POST");
                link(links, "revisors", path("/api/v1/editor/revisors").toUriString(), "GET");
            }
        }
        if (access.published() && villageId.equals(access.villageId()))
            link(links, "village", path("/api/v1/geography/villages/{id}")
                    .buildAndExpand(villageId).toUriString(), "GET");
        // Save rejects a draft containing any already-applied change.
        if (access.updatable(villageId, version))
            link(links, "update", path("/api/v1/editor/villages/{id}")
                    .buildAndExpand(villageId).toUriString(), "PATCH");
        if (access.deletable(version))
            link(links, "delete", path(DRAFTS + "/{id}")
                    .queryParam("expectedVersion", version).buildAndExpand(requestId).toUriString(), "DELETE");
        if (access.submittable(villageId, version))
        {
            link(links, "submit", path(DRAFTS + "/{id}/submit")
                    .buildAndExpand(requestId).toUriString(), "POST");
            link(links, "revisors", path("/api/v1/editor/revisors").toUriString(), "GET");
        }
        return links;
    }

    /**
     * Adds a named navigation link to a JSON response object.
     *
     * @param links the links supplied to this operation
     * @param relation the relation supplied to this operation
     * @param href the relative path and optional query parameters for the link
     * @param method the HTTP method for the link
     */
    private void link(ObjectNode links, String relation, String href, String method)
    {
        links.set(relation, json.valueToTree(new ApiLink(href, method)));
    }

    /**
     * Builds a relative API route including the current servlet context path.
     *
     * @param path the path supplied to this operation
     * @return the resulting uri components builder
     */
    private static UriComponentsBuilder path(String path)
    {
        String contextPath = ServletUriComponentsBuilder.fromCurrentContextPath().build().getPath();
        return UriComponentsBuilder.fromPath(Objects.requireNonNullElse(contextPath, "")).path(path);
    }

    /**
     * Builds the page URL used by the draft hypermedia response.
     *
     * @param page the zero-based page index
     * @param size the maximum number of items per page
     * @param search the filters and pagination selected by the caller
     * @return the page URL value
     */
    private static String pageUrl(int page, int size, VillageDraftSearchRequest search)
    {
        var uri = path(DRAFTS).queryParam("page", page).queryParam("size", size);
        if (search.villageId() != null) uri.queryParam("villageId", search.villageId());
        return uri.build().toUriString();
    }
}
