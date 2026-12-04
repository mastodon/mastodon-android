package org.joinmastodon.android.fragments.account_list;

import android.content.res.TypedArray;
import android.graphics.Rect;
import android.os.Bundle;
import android.os.Parcelable;
import android.text.TextUtils;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;

import org.joinmastodon.android.E;
import org.joinmastodon.android.R;
import org.joinmastodon.android.api.requests.accounts.GetAccountFollowing;
import org.joinmastodon.android.api.requests.accounts.GetAccountRelationships;
import org.joinmastodon.android.api.requests.accounts.SearchAccounts;
import org.joinmastodon.android.api.requests.collections.AddCollectionItem;
import org.joinmastodon.android.api.session.AccountSessionManager;
import org.joinmastodon.android.events.CollectionItemAddedEvent;
import org.joinmastodon.android.model.Account;
import org.joinmastodon.android.model.HeaderPaginationList;
import org.joinmastodon.android.model.Relationship;
import org.joinmastodon.android.model.collections.WrappedCollectionItem;
import org.joinmastodon.android.model.viewmodel.AccountViewModel;
import org.joinmastodon.android.ui.DividerItemDecoration;
import org.joinmastodon.android.ui.utils.HideableSingleViewRecyclerAdapter;
import org.joinmastodon.android.ui.viewholders.AccountViewHolder;
import org.parceler.Parcels;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import me.grishka.appkit.api.Callback;
import me.grishka.appkit.api.ErrorResponse;
import me.grishka.appkit.api.SimpleCallback;
import me.grishka.appkit.utils.MergeRecyclerAdapter;
import me.grishka.appkit.utils.V;

public class AddCollectionMembersFragment extends AccountSearchFragment{
	private HashSet<String> accountIDsInList=new HashSet<>();
	private HashSet<String> removedAccountIDs=new HashSet<>();
	private ArrayList<Account> addedAccounts=new ArrayList<>();
	private AccountsAdapter mustFollowAdapter, unavailableAdapter;
	private MergeRecyclerAdapter mergeAdapter;
	private ArrayList<AccountViewModel> mustFollowAccounts=new ArrayList<>(), unavailableAccounts=new ArrayList<>();
	private String existingCollectionID;

	private HideableSingleViewRecyclerAdapter mustFollowSectionHeader, unavailableSectionHeader;
	private int maxAccounts;

	@Override
	public void onCreate(Bundle savedInstanceState){
		super.onCreate(savedInstanceState);
		accountIDsInList.addAll((savedInstanceState==null ? getArguments() : savedInstanceState).getStringArrayList("accountIDs"));
		maxAccounts=AccountSessionManager.get(accountID).getInstanceInfo().getCollectionsMaxItems();
		existingCollectionID=getArguments().getString("collectionID");
		loadData();
	}

	@Override
	public void onDestroy(){
		if(existingCollectionID==null && (!removedAccountIDs.isEmpty() || !addedAccounts.isEmpty())){
			Bundle res=new Bundle();
			res.putStringArrayList("removedAccounts", new ArrayList<>(removedAccountIDs));
			res.putParcelableArray("addedAccounts", addedAccounts.stream().map(Parcels::wrap).toArray(Parcelable[]::new));
			setResult(true, res);
		}
		super.onDestroy();
	}

	@Override
	public void onViewCreated(View view, Bundle savedInstanceState){
		super.onViewCreated(view, savedInstanceState);
		list.addItemDecoration(new RecyclerView.ItemDecoration(){
			@Override
			public void getItemOffsets(@NonNull Rect outRect, @NonNull View view, @NonNull RecyclerView parent, @NonNull RecyclerView.State state){
				int pos=parent.getChildViewHolder(view).getAbsoluteAdapterPosition();
				RecyclerView.Adapter<?> adapter=mergeAdapter.getAdapterForPosition(pos);
				int innerPos=mergeAdapter.getAdapterPosition(pos);
				if(adapter instanceof AccountsAdapter && innerPos==adapter.getItemCount()-1)
					outRect.bottom=V.dp(8);
			}
		});
		list.addItemDecoration(new DividerItemDecoration(getActivity(), R.attr.colorM3OutlineVariant, 1, 0, 0, vh->{
			int pos=vh.getAbsoluteAdapterPosition();
			RecyclerView.Adapter<?> adapter=mergeAdapter.getAdapterForPosition(pos);
			int innerPos=mergeAdapter.getAdapterPosition(pos);
			return adapter instanceof AccountsAdapter && innerPos==adapter.getItemCount()-1;
		}));
	}

	@Override
	protected void doLoadData(int offset, int count){
		if(TextUtils.isEmpty(currentQuery)){
			currentRequest=new GetAccountFollowing(AccountSessionManager.get(accountID).self.id, null, count)
					.setCallback(new SimpleCallback<>(this){
						@Override
						public void onSuccess(HeaderPaginationList<Account> result){
							setEmptyText("");
							processLoadedAccounts(result);
						}
					})
					.exec(accountID);
		}else{
			refreshing=true;
			currentRequest=new SearchAccounts(currentQuery, 0, 0, true, false)
					.setCallback(new SimpleCallback<>(this){
						@Override
						public void onSuccess(List<Account> result){
							setEmptyText(R.string.no_search_results);
							processLoadedAccounts(result);
						}
					})
					.exec(accountID);
		}
	}

	@Override
	protected String getSearchViewPlaceholder(){
		return getString(R.string.create_collection_accounts_search);
	}

	@Override
	protected void onConfigureViewHolder(AccountViewHolder holder){
		holder.setStyle(AccountViewHolder.AccessoryType.CUSTOM_BUTTON, false);
		holder.setOnLongClickListener(vh->false);
		Button button=holder.getButton();
		button.setPadding(V.dp(24), 0, V.dp(24), 0);
		button.setMinimumWidth(0);
		button.setMinWidth(0);
		button.setOnClickListener(v->{
			AccountViewModel account=holder.getItem();
			if(existingCollectionID!=null){
				holder.setActionProgressVisible(true);
				holder.itemView.setHasTransientState(true);
				new AddCollectionItem(existingCollectionID, account.account.id)
						.setCallback(new Callback<>(){
							@Override
							public void onSuccess(WrappedCollectionItem result){
								holder.setActionProgressVisible(false);
								accountIDsInList.add(account.account.id);
								E.post(new CollectionItemAddedEvent(accountID, existingCollectionID, result.collectionItem, account.account));
								holder.itemView.setHasTransientState(false);
								if(getActivity()==null)
									return;
								if(accountIDsInList.size()==maxAccounts)
									rebindAllItems();
								else
									onBindViewHolder(holder);
							}

							@Override
							public void onError(ErrorResponse error){
								if(getActivity()==null)
									return;
								error.showToast(getActivity());
								holder.setActionProgressVisible(false);
								holder.itemView.setHasTransientState(false);
							}
						})
						.exec(accountID);
			}else if(accountIDsInList.contains(account.account.id)){
				boolean wasMax=accountIDsInList.size()==maxAccounts;
				accountIDsInList.remove(account.account.id);
				removedAccountIDs.add(account.account.id);
				addedAccounts.removeIf(a->a.id.equals(account.account.id));
				if(wasMax)
					rebindAllItems();
			}else{
				accountIDsInList.add(account.account.id);
				removedAccountIDs.remove(account.account.id);
				addedAccounts.add(account.account);
				if(accountIDsInList.size()==maxAccounts)
					rebindAllItems();
			}
			onBindViewHolder(holder);
		});
	}

	@Override
	protected void onBindViewHolder(AccountViewHolder holder){
		AccountViewModel avm=holder.getItem();
		Button button=holder.getButton();
		if(avm.account.featureApproval==null || !avm.account.featureApproval.isAllowed()){
			button.setVisibility(View.GONE);
			holder.itemView.setAlpha(0.6f);
			return;
		}
		button.setVisibility(View.VISIBLE);
		holder.itemView.setAlpha(1);
		int textRes, styleRes;
		if(accountIDsInList.contains(avm.account.id)){
			if(existingCollectionID==null){
				textRes=R.string.remove;
				styleRes=R.style.Widget_Mastodon_M3_Button_Tonal_Error;
				button.setEnabled(true);
			}else{
				button.setVisibility(View.GONE);
				return;
			}
		}else{
			textRes=R.string.add;
			styleRes=R.style.Widget_Mastodon_M3_Button_Filled;
			button.setEnabled(accountIDsInList.size()<maxAccounts);
		}
		button.setText(textRes);
		TypedArray ta=button.getContext().obtainStyledAttributes(styleRes, new int[]{android.R.attr.background});
		button.setBackground(ta.getDrawable(0));
		ta.recycle();
		ta=button.getContext().obtainStyledAttributes(styleRes, new int[]{android.R.attr.textColor});
		button.setTextColor(ta.getColorStateList(0));
		ta.recycle();
	}

	@Override
	protected RecyclerView.Adapter<?> getAdapter(){
		View mustFollowHeader=makeSectionHeader(R.string.collection_cant_add_must_follow, R.string.collection_cant_add_must_follow_description);
		View unavailableHeader=makeSectionHeader(R.string.collection_cant_add, R.string.collection_cant_add_description);

		mergeAdapter=new MergeRecyclerAdapter();
		mergeAdapter.addAdapter(super.getAdapter());

		mergeAdapter.addAdapter(mustFollowSectionHeader=new HideableSingleViewRecyclerAdapter(mustFollowHeader));
		mustFollowAdapter=new AccountsAdapter(mustFollowAccounts);
		mergeAdapter.addAdapter(mustFollowAdapter);

		mergeAdapter.addAdapter(unavailableSectionHeader=new HideableSingleViewRecyclerAdapter(unavailableHeader));
		unavailableAdapter=new AccountsAdapter(unavailableAccounts);
		mergeAdapter.addAdapter(unavailableAdapter);

		return mergeAdapter;
	}

	private View makeSectionHeader(int title, int subtitle){
		View v=getLayoutInflater().inflate(R.layout.item_collection_account_search_section, list, false);
		TextView titleView=v.findViewById(R.id.title);
		TextView subtitleView=v.findViewById(R.id.subtitle);
		titleView.setText(title);
		subtitleView.setText(subtitle);
		return v;
	}

	@Override
	protected void loadRelationships(List<AccountViewModel> accounts){
		// no-op
	}

	@Override
	public void onSaveInstanceState(Bundle outState){
		super.onSaveInstanceState(outState);
		outState.putStringArrayList("accountIDs", new ArrayList<>(accountIDsInList));
	}

	@Override
	protected boolean allowEmptyQuery(){
		return true;
	}

	private void processLoadedAccounts(List<Account> accounts){
		HashSet<String> needRelationships=new HashSet<>();
		for(Account a:accounts){
			if(a.featureApproval!=null && !a.featureApproval.isAllowed() && a.featureApproval.canBeAddedByFollowers()){
				needRelationships.add(a.id);
			}
		}
		if(needRelationships.isEmpty()){
			processLoadedAccounts(accounts, Map.of());
		}else{
			currentRequest=new GetAccountRelationships(needRelationships)
					.setCallback(new SimpleCallback<>(this){
						@Override
						public void onSuccess(List<Relationship> result){
							processLoadedAccounts(accounts, result.stream().collect(Collectors.toMap(r->r.id, Function.identity(), (a, b)->b)));
						}
					})
					.exec(accountID);
		}
	}

	private void processLoadedAccounts(List<Account> accounts, Map<String, Relationship> relationships){
		ArrayList<AccountViewModel> availableAccounts=new ArrayList<>();
		mustFollowAccounts.clear();
		unavailableAccounts.clear();
		for(Account a:accounts){
			AccountViewModel avm=new AccountViewModel(a, accountID, getActivity());
			if(a.featureApproval!=null && !a.featureApproval.isAllowed() && a.featureApproval.canBeAddedByFollowers() && relationships.containsKey(a.id) && !relationships.get(a.id).following){
				mustFollowAccounts.add(avm);
			}else if(a.featureApproval==null || !a.featureApproval.isAllowed()){
				unavailableAccounts.add(avm);
			}else{
				availableAccounts.add(avm);
			}
		}

		unavailableSectionHeader.setVisible(!unavailableAccounts.isEmpty());
		mustFollowSectionHeader.setVisible(!mustFollowAccounts.isEmpty());
		onDataLoaded(availableAccounts, false);
	}

	private void rebindAllItems(){
		for(int i=0;i<list.getChildCount();i++){
			if(list.getChildViewHolder(list.getChildAt(i)) instanceof AccountViewHolder avh)
				onBindViewHolder(avh);
		}
	}
}
