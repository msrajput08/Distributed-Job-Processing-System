package com.jobflow.common.service;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import com.jobflow.common.entity.Job;
import org.apache.commons.csv.*;
import org.springframework.stereotype.Component;
import java.io.*;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import java.util.regex.Pattern;
@Component
public class JobHandlers {
 private final ObjectMapper mapper;
 public JobHandlers(ObjectMapper mapper){this.mapper=mapper;}
 public String execute(Job.Type type,String input) throws Exception {
  JsonNode p=mapper.readTree(input);
  if(p==null || !p.isObject())throw new IllegalArgumentException("Payload must be an object");
  Object result=switch(type){
   case SHA256 -> Map.of("sha256",HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(text(p,"text").getBytes(StandardCharsets.UTF_8))));
   case TEXT_ANALYSIS -> analyze(text(p,"text"));
   case JSON_TRANSFORM -> {JsonNode value=mapper.reader().with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS).readTree(text(p,"json"));if(value==null || value.isMissingNode())throw new IllegalArgumentException("Empty JSON");yield Map.of("valid",true,"value",value,"pretty",mapper.writerWithDefaultPrettyPrinter().writeValueAsString(value));}
   case CSV_SUMMARY -> csv(text(p,"csv"));
   case AGGREGATE -> aggregate(p.get("values"));
  };
  return mapper.writeValueAsString(result);
 }
 public static void validateShape(Job.Type type,JsonNode p){
  if(p==null || !p.isObject() || p.toString().length()>100000)throw new IllegalArgumentException("Payload must be an object up to 100,000 characters");
  switch(type){
   case SHA256,TEXT_ANALYSIS -> text(p,"text");
   case CSV_SUMMARY -> text(p,"csv");
   case JSON_TRANSFORM -> text(p,"json");
   case AGGREGATE -> {if(!p.path("values").isArray() || p.path("values").isEmpty() || p.path("values").size()>10000)throw new IllegalArgumentException("values must contain 1 to 10,000 entries");}
  }
 }
 private static String text(JsonNode p,String field){if(!p.path(field).isTextual() || p.path(field).asText().isBlank())throw new IllegalArgumentException(field+" must be non-empty text");return p.path(field).asText();}
 private static Map<String,Object> analyze(String s){
  var words=Pattern.compile("[\\p{L}\\p{N}]+").matcher(s.toLowerCase(Locale.ROOT));Map<String,Integer> counts=new TreeMap<>();int total=0;
  while(words.find()){counts.merge(words.group(),1,Integer::sum);total++;}
  var top=counts.entrySet().stream().sorted(Map.Entry.<String,Integer>comparingByValue().reversed().thenComparing(Map.Entry.comparingByKey())).limit(100).toList();
  return Map.of("characters",s.length(),"words",total,"uniqueWords",counts.size(),"topWords",top);
 }
 private static Map<String,Object> csv(String s) throws IOException {
  try(CSVParser parser=CSVFormat.DEFAULT.builder().setHeader().setSkipHeaderRecord(true).get().parse(new StringReader(s))){
   List<String> headers=parser.getHeaderNames();Map<String,Integer> filled=new LinkedHashMap<>();headers.forEach(h->filled.put(h,0));int rows=0;
   for(CSVRecord row:parser){if(!row.isConsistent())throw new IllegalArgumentException("Inconsistent CSV row "+row.getRecordNumber());rows++;for(String h:headers)if(!row.get(h).isBlank())filled.merge(h,1,Integer::sum);}
   return Map.of("rows",rows,"columns",headers,"nonEmptyByColumn",filled);
  }
 }
 private static Map<String,Object> aggregate(JsonNode values){
  if(values==null || !values.isArray()||values.isEmpty())throw new IllegalArgumentException("values required");
  BigDecimal sum=BigDecimal.ZERO,min=null,max=null;
  for(JsonNode v:values){if(!v.isNumber())throw new IllegalArgumentException("Every value must be numeric");BigDecimal n=v.decimalValue();sum=sum.add(n);min=min==null?n:min.min(n);max=max==null?n:max.max(n);}
  return Map.of("count",values.size(),"sum",sum,"min",min,"max",max,"average",sum.divide(BigDecimal.valueOf(values.size()),java.math.MathContext.DECIMAL64));
 }
}