package org.joinmastodon.android.api.requests.collections;

import org.joinmastodon.android.api.MastodonAPIRequest;
import org.joinmastodon.android.model.collections.WrappedCollection;

import java.util.List;

public class UpdateCollection extends MastodonAPIRequest<WrappedCollection>{
	public UpdateCollection(String collectionID, String name, String description, String language, String tagName, boolean sensitive, boolean discoverable, List<String> accountIDs){
		super(HttpMethod.PATCH, "/collections/"+collectionID, WrappedCollection.class);
		record RequestBody(String name, String description, String language, String tagName, boolean sensitive, boolean discoverable, List<String> accountIds){}
		setRequestBody(new RequestBody(name, description, language, tagName, sensitive, discoverable, accountIDs));
	}
}
