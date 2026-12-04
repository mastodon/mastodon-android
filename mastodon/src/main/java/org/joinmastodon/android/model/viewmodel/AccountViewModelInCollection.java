package org.joinmastodon.android.model.viewmodel;

import android.content.Context;

import org.joinmastodon.android.model.Account;
import org.joinmastodon.android.model.collections.CollectionItem;

public class AccountViewModelInCollection extends AccountViewModel{
	public final CollectionItem item;
	public final int initialIndex;

	public AccountViewModelInCollection(Account account, String accountID, Context context, CollectionItem item, int initialIndex){
		super(account, accountID, true, context);
		this.item=item;
		this.initialIndex=initialIndex;
	}
}
