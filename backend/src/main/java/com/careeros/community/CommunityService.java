package com.careeros.community;

import com.careeros.common.*;
import java.time.OffsetDateTime;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.*;

@Service
@Transactional
class CommunityService {
    record Card(UUID id,String alias,String body) {}
    record Item(UUID id,String kind,String body,OffsetDateTime createdAt,boolean mine,boolean hidden,
                String alias,UUID profileId,long likes,boolean liked,long replies) {}
    enum Reason { SPAM,HARASSMENT,MISINFORMATION,PRIVACY,OTHER }
    private final CommunityRepository store;
    CommunityService(CommunityRepository store) { this.store=store; }

    Card profile(UUID id) { return store.profile(id); }
    Optional<Card> mine(UUID user) { return store.mine(user); }

    PageResult<Item> list(UUID user,String kind,UUID parent,String term,int page,boolean mine) {
        if(term.length()>120) throw Workspace.invalid("Shorten the search.");
        if(parent!=null) store.visible(parent,true);
        return store.list(user,kind,parent,term.strip(),page,mine);
    }

    private void reserve(UUID user) {
        if (!store.reserve(user)) throw new ResponseStatusException(TOO_MANY_REQUESTS,"Wait a minute before posting again.");
    }

    UUID publish(UUID user,String alias,UUID parent,String body) {
        reserve(user);
        if (parent!=null) store.visible(parent,true);
        String text=body.strip().replaceAll("[\\p{Cf}\\p{Cc}&&[^\\n]]","").replaceAll("[ \\t]+"," ");
        if (text.isBlank()) throw Workspace.invalid("Enter visible text.");
        if (store.duplicate(user,text)) throw new ResponseStatusException(CONFLICT,"You recently shared that message.");
        return store.publish(user,alias!=null?"PROFILE":parent==null?"POST":"COMMENT",parent,
            alias==null?null:alias.strip(),text);
    }

    void delete(UUID user,UUID id) { store.delete(user,id); }

    void like(UUID user,UUID id,boolean on) {
        if(on) { reserve(user); store.visible(id,true); }
        store.like(user,id,on);
    }

    void report(UUID user,UUID id,Reason reason) {
        reserve(user);
        store.visible(id,false);
        store.report(user,id,reason.name());
    }
}
