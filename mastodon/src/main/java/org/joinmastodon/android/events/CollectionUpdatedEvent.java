package org.joinmastodon.android.events;

import org.joinmastodon.android.model.collections.AccountCollection;

public record CollectionUpdatedEvent(String accountID, AccountCollection collection){
}
