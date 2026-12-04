package org.joinmastodon.android.api.requests.collections;

import org.joinmastodon.android.api.ResultlessMastodonAPIRequest;

public class DeleteCollection extends ResultlessMastodonAPIRequest{
	public DeleteCollection(String id){
		super(HttpMethod.DELETE, "/collections/"+id);
	}
}
