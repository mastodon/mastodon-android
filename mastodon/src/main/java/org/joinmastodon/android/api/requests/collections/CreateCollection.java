package org.joinmastodon.android.api.requests.collections;

import org.joinmastodon.android.api.MastodonAPIRequest;
import org.joinmastodon.android.model.collections.WrappedCollection;

import java.util.List;

public class CreateCollection extends MastodonAPIRequest<WrappedCollection>{
	public CreateCollection(String name, String description, String language, String tagName, boolean sensitive, boolean discoverable, List<String> accountIDs){
		super(HttpMethod.POST, "/collections", WrappedCollection.class);
		record RequestBody(String name, String description, String language, String tagName, boolean sensitive, boolean discoverable, List<String> accountIds){}
		setRequestBody(new RequestBody(name, description, language, tagName, sensitive, discoverable, accountIDs));
	}
}
