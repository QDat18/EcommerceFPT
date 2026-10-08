package com.example.ecommerce.service;
import com.example.ecommerce.exception.ReportParamsException;
import com.example.ecommerce.repository.ReportDefinitionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.*;
import java.time.temporal.ChronoUnit;
import java.util.*;
@Component @RequiredArgsConstructor
public class ReportParamValidator {
    private final ReportDefinitionRepository definitions;
    public Map<String,Object> validate(ReportDefinitionRepository.Definition definition,Map<String,Object> input) {
        Map<String,Object> values=new LinkedHashMap<>();
        List<Map<String,String>> errors=new ArrayList<>();
        for(var param:definition.params()) {
            Object raw=input==null?null:input.get(param.name());
            if(raw==null || raw instanceof String text && text.isBlank()) {
                if(param.required()) errors.add(error(param.name(),"REQUIRED"));
                values.put(param.name(),null); continue;
            }
            try {
                Object value=switch(param.dataType()) {
                    case "DATE" -> {
                        if(!(raw instanceof String text)) throw new IllegalArgumentException();
                        if(!text.matches("\\d{4}-\\d{2}-\\d{2}")) throw new DateTimeParseException("Invalid format",text,0);
                        yield LocalDate.parse(text,DateTimeFormatter.ISO_LOCAL_DATE);
                    }
                    case "LONG" -> new BigDecimal(raw.toString()).longValueExact();
                    case "DECIMAL" -> new BigDecimal(raw.toString());
                    default -> throw new IllegalStateException("Unsupported report datatype: "+param.dataType());
                };
                values.put(param.name(),value);
                if(param.lookupSql()!=null && !definitions.existsFor(param,value)) errors.add(error(param.name(),"NOT_FOUND"));
            } catch(DateTimeParseException ex) { errors.add(Map.of("param",param.name(),"reason","INVALID_FORMAT","expected",param.format()==null?"yyyy-MM-dd":param.format())); }
            catch(IllegalArgumentException | ArithmeticException ex) { errors.add(error(param.name(),"INVALID_TYPE")); }
        }
        for(var param:definition.params()) if(param.rangeStart()!=null && values.get(param.name()) instanceof LocalDate end
                && values.get(param.rangeStart()) instanceof LocalDate start) {
            long days=ChronoUnit.DAYS.between(start,end)+1;
            if(days<=0) errors.add(error(param.name(),"RANGE_INVALID"));
            else if(param.maxDays()!=null && days>param.maxDays()) errors.add(error(param.name(),"RANGE_TOO_LONG"));
        }
        if(!errors.isEmpty()) throw new ReportParamsException(errors);
        return values;
    }
    private Map<String,String> error(String param,String reason) { return Map.of("param",param,"reason",reason); }
}
