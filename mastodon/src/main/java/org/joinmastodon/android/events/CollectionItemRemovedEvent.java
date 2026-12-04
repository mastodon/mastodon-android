package org.joinmastodon.android.events;

public record CollectionItemRemovedEvent(String accountID, String collectionID, String collectionAccountID){
}
