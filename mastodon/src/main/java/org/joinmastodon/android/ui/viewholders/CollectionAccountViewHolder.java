package org.joinmastodon.android.ui.viewholders;

import android.app.Fragment;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import org.joinmastodon.android.R;
import org.joinmastodon.android.model.Relationship;
import org.joinmastodon.android.model.viewmodel.AccountViewModel;
import org.joinmastodon.android.ui.utils.UiUtils;

import java.time.ZoneId;
import java.util.Map;

public class CollectionAccountViewHolder extends AccountViewHolder{
	private final TextView postCount, lastActivity;

	public CollectionAccountViewHolder(Fragment fragment, ViewGroup list, Map<String, Relationship> relationships){
		super(fragment, list, relationships, R.layout.item_account_list_collection);
		postCount=findViewById(R.id.posts_count);
		lastActivity=findViewById(R.id.last_activity);
	}

	@Override
	public void onBind(AccountViewModel item){
		super.onBind(item);
		postCount.setText(UiUtils.abbreviateNumber(item.account.statusesCount));
		lastActivity.setText(item.account.lastStatusAt==null ? "-" : UiUtils.formatDateDay(itemView.getContext(), item.account.lastStatusAt.atStartOfDay(ZoneId.systemDefault())));
	}

	@Override
	protected void bindFollowerCount(){
		followers.setText(UiUtils.abbreviateNumber(item.account.followersCount));
	}

	@Override
	protected void bindVerifiedLink(){
		if(item.verifiedLink!=null){
			verifiedLink.setVisibility(View.VISIBLE);
			verifiedLink.setText(item.verifiedLink);
		}else{
			verifiedLink.setVisibility(View.GONE);
		}
	}
}
