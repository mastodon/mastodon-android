package org.joinmastodon.android.events;

import org.joinmastodon.android.model.collections.AccountCollection;

public record CollectionCreatedEvent(String accountID, AccountCollection collection){
}
