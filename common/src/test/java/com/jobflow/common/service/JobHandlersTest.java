package com.jobflow.common.service;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jobflow.common.entity.Job;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class JobHandlersTest {
 final ObjectMapper mapper=new ObjectMapper();
 final JobHandlers handlers=new JobHandlers(mapper);
 @Test void hash() throws Exception {assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",mapper.readTree(handlers.execute(Job.Type.SHA256,"{\"text\":\"abc\"}")).get("sha256").asText());}
 @Test void words() throws Exception {var r=mapper.readTree(handlers.execute(Job.Type.TEXT_ANALYSIS,"{\"text\":\"Hello hello world!\"}"));assertEquals(3,r.get("words").asInt());assertEquals(2,r.get("uniqueWords").asInt());}
 @Test void csv() throws Exception {var r=mapper.readTree(handlers.execute(Job.Type.CSV_SUMMARY,"{\"csv\":\"a,b\\n1,2\\n3,\\n\"}"));assertEquals(2,r.get("rows").asInt());assertEquals(1,r.get("nonEmptyByColumn").get("b").asInt());}
 @Test void aggregate() throws Exception {var r=mapper.readTree(handlers.execute(Job.Type.AGGREGATE,"{\"values\":[1,2,3]}"));assertEquals(6,r.get("sum").asInt());assertEquals(2,r.get("average").asInt());}
 @Test void badAggregate(){assertThrows(IllegalArgumentException.class,()->handlers.execute(Job.Type.AGGREGATE,"{\"values\":[1,\"a\"]}"));}
 @Test void json() throws Exception {assertTrue(mapper.readTree(handlers.execute(Job.Type.JSON_TRANSFORM,"{\"json\":\"{\\\"a\\\":1}\"}")).get("valid").asBoolean());}
 @Test void invalidJson(){assertThrows(Exception.class,()->handlers.execute(Job.Type.JSON_TRANSFORM,"{\"json\":\"not json\"}"));}
 @Test void validateShape() throws Exception {assertThrows(IllegalArgumentException.class,()->JobHandlers.validateShape(Job.Type.SHA256,mapper.readTree("{}")));}
}