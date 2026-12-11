package org.example.controller;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.example.dto.ApiResponse;
import org.example.service.SchemaService;
import org.postgresql.util.PGobject;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.*;
import java.util.regex.Pattern;

@RestController
@RequestMapping("/api/tables/{tableName}/data")
public class TableDataController {
    private static final Pattern IDENTIFIER = Pattern.compile("^[a-z0-9_]{1,63}$");
    private final JdbcTemplate jdbc;
    private final SchemaService schema;
    private final ObjectMapper mapper;

    public TableDataController(JdbcTemplate jdbc, SchemaService schema, ObjectMapper mapper) {
        this.jdbc = jdbc; this.schema = schema; this.mapper = mapper;
    }

    @GetMapping
    public List<Map<String,Object>> list(@PathVariable String tableName) {
        String t=schema.requireTable(tableName);
        List<Map<String,Object>> rows=jdbc.queryForList("SELECT * FROM public.\""+t+"\" ORDER BY id DESC LIMIT 100");
        return normalize(rows);
    }

    @PostMapping
    public ResponseEntity<Map<String,Object>> insert(@PathVariable String tableName, @RequestBody Map<String,Object> body) {
        String t=schema.requireTable(tableName);
        if(body==null||body.isEmpty()) throw new IllegalArgumentException("Record body must contain fields");
        List<String> columns=new ArrayList<>(); List<Object> values=new ArrayList<>();
        for(var e:body.entrySet()) {
            String col=e.getKey();
            if(col==null||!IDENTIFIER.matcher(col).matches()) throw new IllegalArgumentException("Invalid column name");
            List<String> types=jdbc.queryForList("SELECT data_type FROM information_schema.columns WHERE table_schema='public' AND table_name=? AND column_name=?",String.class,t,col);
            if(types.isEmpty()) throw new IllegalArgumentException("Unknown column: "+col);
            columns.add("\""+col+"\""); values.add(jdbcValue(types.get(0),e.getValue()));
        }
        String marks=String.join(",",Collections.nCopies(values.size(),"?"));
        Map<String,Object> inserted=jdbc.queryForMap("INSERT INTO public.\""+t+"\" ("+String.join(",",columns)+") VALUES ("+marks+") RETURNING *",values.toArray());
        return ResponseEntity.status(HttpStatus.CREATED).body(normalizeOne(inserted));
    }

    @GetMapping("/{recordId}")
    public Map<String,Object> get(@PathVariable String tableName,@PathVariable long recordId) {
        String t=schema.requireTable(tableName);
        List<Map<String,Object>> rows=jdbc.queryForList("SELECT * FROM public.\""+t+"\" WHERE id=?",recordId);
        if(rows.isEmpty()) throw new NoSuchElementException("Record not found");
        return normalizeOne(rows.get(0));
    }

    @DeleteMapping("/{recordId}")
    public ApiResponse delete(@PathVariable String tableName,@PathVariable long recordId) {
        String t=schema.requireTable(tableName);
        int count=jdbc.update("DELETE FROM public.\""+t+"\" WHERE id=?",recordId);
        if(count==0) throw new NoSuchElementException("Record not found");
        return new ApiResponse(true,"Record deleted successfully");
    }

    private List<Map<String,Object>> normalize(List<Map<String,Object>> rows) { return rows.stream().map(this::normalizeOne).toList(); }
    private Map<String,Object> normalizeOne(Map<String,Object> row) {
        Map<String,Object> result=new LinkedHashMap<>();
        row.forEach((k,v)->result.put(k, v instanceof PGobject pg ? parse(pg.getValue()) : v));
        return result;
    }
    private Object parse(String json) {
        try { return json==null?null:mapper.readValue(json,Object.class); }
        catch(JsonProcessingException e) { return json; }
    }
    private Object jdbcValue(String type,Object value) {
        if(value==null) return null;
        try {
            return switch(type) {
                case "jsonb", "json" -> {
                    PGobject json=new PGobject(); json.setType(type); json.setValue(value instanceof String s ? s : mapper.writeValueAsString(value)); yield json;
                }
                case "uuid" -> value instanceof UUID ? value : UUID.fromString(value.toString());
                case "date" -> value instanceof java.sql.Date ? value : java.sql.Date.valueOf(value.toString());
                case "timestamp without time zone" -> value instanceof java.sql.Timestamp ? value : java.sql.Timestamp.valueOf(value.toString().replace('T',' '));
                case "timestamp with time zone" -> value instanceof java.time.OffsetDateTime ? value : java.time.OffsetDateTime.parse(value.toString());
                default -> value;
            };
        } catch(Exception e) { throw new IllegalArgumentException("Invalid value for PostgreSQL type " + type, e); }
    }
}
