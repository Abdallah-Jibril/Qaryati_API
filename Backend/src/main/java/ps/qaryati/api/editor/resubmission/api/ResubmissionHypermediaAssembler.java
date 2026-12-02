package ps.qaryati.api.editor.resubmission.api;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import ps.qaryati.api.editor.resubmission.api.dto.ResubmissionResponse;
import ps.qaryati.api.shared.web.ApiLink;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;

/** Provides read-only navigation after a rejected request is resubmitted. */
@Component
@RequiredArgsConstructor
public class ResubmissionHypermediaAssembler
{
    private final ObjectMapper json;

    public ObjectNode submitted(ResubmissionResponse response)
    {
        ObjectNode body = json.valueToTree(response);
        ObjectNode links = json.createObjectNode();
        String review = "/api/v1/editor/submissions/" + response.submissionId() + "/review";
        links.set("review", json.valueToTree(new ApiLink(review, "GET")));
        if ("PENDING_REVIEW".equals(response.status()))
        {
            String withdraw = "/api/v1/editor/submissions/" + response.submissionId() + "/withdraw";
            links.set("withdraw", json.valueToTree(new ApiLink(withdraw, "POST")));
        }
        body.set("_links", links);
        return body;
    }
}
