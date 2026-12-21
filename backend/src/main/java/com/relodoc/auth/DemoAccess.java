package com.relodoc.auth;

import com.relodoc.common.exception.*;
import com.relodoc.document.DocumentRepository;
import com.relodoc.user.UserRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
@Transactional(readOnly = true)
public class DemoAccess {
    private final UserRepository users;
    private final DocumentRepository documents;

    public DemoAccess(UserRepository users, DocumentRepository documents) {
        this.users = users;
        this.documents = documents;
    }

    public UUID group(UUID actor) {
        return users.findById(actor)
                .filter(com.relodoc.user.User::isEnabled)
                .orElseThrow(() -> new ApplicationException(ErrorCode.ACCESS_DENIED))
                .getDemoGroupId();
    }

    public void document(UUID actor, UUID document) {
        UUID group = group(actor);
        var d =
                documents
                        .findById(document)
                        .orElseThrow(() -> new ApplicationException(ErrorCode.RESOURCE_NOT_FOUND));
        if (!Objects.equals(
                group, d.getChecklistItem().getRelocationCase().getOwner().getDemoGroupId()))
            throw new ApplicationException(ErrorCode.RESOURCE_NOT_FOUND);
    }
}
