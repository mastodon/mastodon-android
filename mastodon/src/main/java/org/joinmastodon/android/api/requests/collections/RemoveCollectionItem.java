package org.joinmastodon.android.api.requests.collections;

import org.joinmastodon.android.api.ResultlessMastodonAPIRequest;

public class RemoveCollectionItem extends ResultlessMastodonAPIRequest{
	public RemoveCollectionItem(String collectionID, String itemID){
		super(HttpMethod.DELETE, "/collections/"+collectionID+"/items/"+itemID);
	}
}
