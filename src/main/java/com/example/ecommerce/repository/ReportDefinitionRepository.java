package com.example.ecommerce.repository;
import com.example.ecommerce.exception.ResourceNotFoundException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import java.util.List;
@Repository
public class ReportDefinitionRepository {
    private final JdbcTemplate jdbc;
    private final com.example.ecommerce.service.cache.BoundedReferenceCache<String,Definition> cache;
    public ReportDefinitionRepository(JdbcTemplate jdbc,
            @org.springframework.beans.factory.annotation.Value("${app.cache.reference.enabled:true}") boolean enabled,
            @org.springframework.beans.factory.annotation.Value("${app.cache.reference.ttl:5m}") java.time.Duration ttl,
            @org.springframework.beans.factory.annotation.Value("${app.cache.reference.max-entries:128}") int maxEntries) {
        this.jdbc = jdbc;
        this.cache = new com.example.ecommerce.service.cache.BoundedReferenceCache<>(enabled,ttl,maxEntries,java.time.Clock.systemUTC());
    }
    public Definition find(String code) {
        return cache.get(code, () -> load(code));
    }
    private Definition load(String code) {
        var rows=jdbc.query("SELECT code,name,template_path FROM report_definition WHERE code=?",(r,n)->new Definition(r.getString(1),r.getString(2),r.getString(3),List.of()),code);
        if(rows.isEmpty()) throw new ResourceNotFoundException("Không tìm thấy report: "+code);
        var report=rows.getFirst();
        return new Definition(report.code(),report.name(),report.templatePath(),List.copyOf(params(code)));
    }
    private List<Param> params(String code) {
        return jdbc.query("SELECT * FROM report_param WHERE report_code=? ORDER BY position",(r,n)->new Param(r.getString("name"),r.getString("data_type"),r.getBoolean("required"),
                r.getString("format"),r.getString("range_start"),(Integer)r.getObject("max_days"),r.getString("lookup_sql")),code);
    }
    public boolean existsFor(Param param,Object value) { return jdbc.queryForObject(param.lookupSql(),Long.class,value)>0; }
    public record Definition(String code,String name,String templatePath,List<Param> params) {}
    public record Param(String name,String dataType,boolean required,String format,String rangeStart,Integer maxDays,String lookupSql) {}
}
