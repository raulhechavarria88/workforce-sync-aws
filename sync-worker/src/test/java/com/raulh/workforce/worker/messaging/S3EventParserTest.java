package com.raulh.workforce.worker.messaging;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class S3EventParserTest {

    private final S3EventParser parser = new S3EventParser(JsonMapper.builder().build());

    @Test
    void extractsObjectCreatedRecordsAndDecodesKeys() {
        String body = """
                {"Records":[
                  {"eventName":"ObjectCreated:Put",
                   "s3":{"bucket":{"name":"wfs-dev-inbound"},
                         "object":{"key":"inbound/2026/employees+march%281%29.csv","eTag":"abc123","size":42}}},
                  {"eventName":"ObjectRemoved:Delete",
                   "s3":{"bucket":{"name":"wfs-dev-inbound"},"object":{"key":"old.csv"}}}
                ]}
                """;

        List<S3ObjectRef> refs = parser.parse(body);

        assertThat(refs).containsExactly(
                new S3ObjectRef("wfs-dev-inbound", "inbound/2026/employees march(1).csv", "abc123"));
    }

    @Test
    void ignoresTheS3TestEvent() {
        String body = """
                {"Service":"Amazon S3","Event":"s3:TestEvent","Time":"2026-12-01T10:00:00.000Z",
                 "Bucket":"wfs-dev-inbound","RequestId":"1","HostId":"2"}
                """;

        assertThat(parser.parse(body)).isEmpty();
    }

    @Test
    void rejectsMessagesThatAreNotS3Events() {
        assertThatThrownBy(() -> parser.parse("{\"hello\":\"world\"}"))
                .isInstanceOf(S3EventParser.InvalidEventException.class);
        assertThatThrownBy(() -> parser.parse("not json"))
                .isInstanceOf(S3EventParser.InvalidEventException.class);
    }

    @Test
    void rejectsCreatedEventsWithoutAnEtag() {
        String body = """
                {"Records":[{"eventName":"ObjectCreated:Put",
                  "s3":{"bucket":{"name":"b"},"object":{"key":"k.csv"}}}]}
                """;

        assertThatThrownBy(() -> parser.parse(body))
                .isInstanceOf(S3EventParser.InvalidEventException.class)
                .hasMessageContaining("s3.object.eTag");
    }
}
