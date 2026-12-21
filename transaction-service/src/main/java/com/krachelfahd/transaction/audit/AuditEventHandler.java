package com.krachelfahd.transaction.audit;

import com.krachelfahd.transaction.domain.TransactionMessages.*;
import org.axonframework.config.ProcessingGroup;
import org.axonframework.eventhandling.EventHandler;
import org.axonframework.messaging.annotation.MetaDataValue;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;

@Component
@ProcessingGroup("transaction-audit")
@Transactional
public class AuditEventHandler {
    private final AuditRepository repository;
    public AuditEventHandler(AuditRepository repository) { this.repository=repository; }
    @EventHandler public void on(Created e,@MetaDataValue(value="actor",required=false) String actor) {
        save(e.id(),null,"PENDING",null,actor,e.at());
    }
    @EventHandler public void on(Completed e,@MetaDataValue(value="actor",required=false) String actor) {
        save(e.id(),"PENDING","COMPLETED",null,actor,e.at());
    }
    @EventHandler public void on(Failed e,@MetaDataValue(value="actor",required=false) String actor) {
        save(e.id(),"PENDING","FAILED",e.reason(),actor,e.at());
    }
    @EventHandler public void on(Cancelled e,@MetaDataValue(value="actor",required=false) String actor) {
        save(e.id(),"PENDING","CANCELLED",e.reason(),actor,e.at());
    }
    @EventHandler public void on(Reversed e,@MetaDataValue(value="actor",required=false) String actor) {
        save(e.id(),"COMPLETED","REVERSED",e.reason(),actor,e.at());
    }
    private void save(String id,String previous,String next,String reason,String actor,Instant at) {
        if (!repository.existsById(id+":"+next))
            repository.save(new AuditEntry(id,previous,next,reason,actor==null ? "NON_RENSEIGNE" : actor,at));
    }
}
