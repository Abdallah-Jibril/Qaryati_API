package ps.qaryati.api.editorial.contentrequest.api;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import org.springframework.web.util.UriComponentsBuilder;
import ps.qaryati.api.editorial.contentrequest.api.dto.*;
import ps.qaryati.api.editorial.contentrequest.application.DraftLinkPolicy;
import ps.qaryati.api.editorial.contentrequest.application.DraftLinkPolicy.Access;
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

    public ObjectNode draft(UUID owner, VillageDraftResponse draft)
    {
        ObjectNode result = json.valueToTree(draft);
        var access = policy.load(owner, List.of(draft.requestId())).get(draft.requestId());
        result.set(LINKS, links(draft.requestId(), draft.villageId(), draft.version(), access));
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

    public ObjectNode page(UUID owner, VillageDraftPageResponse page, VillageDraftSearchRequest search)
    {
        ObjectNode result = json.valueToTree(page);
        var ids = page.content().stream().map(VillageDraftSummaryResponse::requestId).toList();
        var availability = policy.load(owner, ids);
        var content = result.withArray("content");
        for (int i = 0; i < page.content().size(); i++)
        {
            var draft = page.content().get(i);
            ((ObjectNode) content.get(i)).set(LINKS, links(draft.requestId(), draft.villageId(),
                    draft.version(), availability.get(draft.requestId())));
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

    private ObjectNode links(UUID requestId, UUID villageId, long version, Access access)
    {
        ObjectNode links = json.createObjectNode();
        if (access == null) return links;
        link(links, "self", path(DRAFTS + "/{id}").buildAndExpand(requestId).toUriString(), "GET");
        link(links, "drafts", path(DRAFTS).toUriString(), "GET");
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
        return links;
    }

    private void link(ObjectNode links, String relation, String href, String method)
    {
        links.set(relation, json.valueToTree(new ApiLink(href, method)));
    }

    private static UriComponentsBuilder path(String path)
    {
        String contextPath = ServletUriComponentsBuilder.fromCurrentContextPath().build().getPath();
        return UriComponentsBuilder.fromPath(Objects.requireNonNullElse(contextPath, "")).path(path);
    }

    private static String pageUrl(int page, int size, VillageDraftSearchRequest search)
    {
        var uri = path(DRAFTS).queryParam("page", page).queryParam("size", size);
        if (search.villageId() != null) uri.queryParam("villageId", search.villageId());
        return uri.build().toUriString();
    }
}
