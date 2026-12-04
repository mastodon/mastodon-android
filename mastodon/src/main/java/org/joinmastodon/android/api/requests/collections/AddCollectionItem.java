package org.joinmastodon.android.api.requests.collections;

import org.joinmastodon.android.api.MastodonAPIRequest;
import org.joinmastodon.android.model.collections.WrappedCollectionItem;

import java.util.Map;

public class AddCollectionItem extends MastodonAPIRequest<WrappedCollectionItem>{
	public AddCollectionItem(String collectionID, String accountID){
		super(HttpMethod.POST, "/collections/"+collectionID+"/items", WrappedCollectionItem.class);
		setRequestBody(Map.of("account_id", accountID));
	}
}
