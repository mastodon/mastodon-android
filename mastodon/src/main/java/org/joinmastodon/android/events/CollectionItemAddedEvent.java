package org.joinmastodon.android.events;

import org.joinmastodon.android.model.Account;
import org.joinmastodon.android.model.collections.CollectionItem;

public record CollectionItemAddedEvent(String accountID, String collectionID, CollectionItem item, Account account){
}
