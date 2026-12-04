package org.joinmastodon.android.fragments.collections;

import android.app.AlertDialog;
import android.content.res.TypedArray;
import android.os.Bundle;
import android.os.Parcelable;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewStub;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.TextView;

import com.squareup.otto.Subscribe;

import org.joinmastodon.android.E;
import org.joinmastodon.android.R;
import org.joinmastodon.android.api.requests.collections.RemoveCollectionItem;
import org.joinmastodon.android.api.session.AccountSessionManager;
import org.joinmastodon.android.events.CollectionItemAddedEvent;
import org.joinmastodon.android.events.CollectionItemRemovedEvent;
import org.joinmastodon.android.fragments.account_list.AddCollectionMembersFragment;
import org.joinmastodon.android.fragments.account_list.BaseAccountListFragment;
import org.joinmastodon.android.model.Account;
import org.joinmastodon.android.model.collections.CollectionItem;
import org.joinmastodon.android.model.viewmodel.AccountViewModel;
import org.joinmastodon.android.model.viewmodel.AccountViewModelInCollection;
import org.joinmastodon.android.ui.DividerItemDecoration;
import org.joinmastodon.android.ui.M3AlertDialogBuilder;
import org.joinmastodon.android.ui.OutlineProviders;
import org.joinmastodon.android.ui.utils.HideableSingleViewRecyclerAdapter;
import org.joinmastodon.android.ui.utils.UiUtils;
import org.joinmastodon.android.ui.viewholders.AccountViewHolder;
import org.joinmastodon.android.ui.viewholders.CollectionAccountViewHolder;
import org.joinmastodon.android.ui.views.NestedRecyclerScrollView;
import org.parceler.Parcels;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import androidx.recyclerview.widget.RecyclerView;
import me.grishka.appkit.Nav;
import me.grishka.appkit.api.Callback;
import me.grishka.appkit.api.ErrorResponse;
import me.grishka.appkit.utils.MergeRecyclerAdapter;
import me.grishka.appkit.utils.V;

public class CreateCollectionAccountListFragment extends BaseAccountListFragment{
	private static final int ADD_ACCOUNTS_RESULT=324;
	private static final int CREATE_COLLECTION_RESULT=927;

	private View buttonBar, searchBar;
	private int maxAccounts;
	private View search;
	private Button nextButton;
	private TextView countHeader;
	private HideableSingleViewRecyclerAdapter countHeaderAdapter;
	private String existingCollectionID;

	@Override
	public void onCreate(Bundle savedInstanceState){
		super.onCreate(savedInstanceState);
		setLayout(R.layout.fragment_create_collection_accounts);
		setEmptyText(R.string.create_collection_accounts_empty);
		setRetainInstance(true);
		setRefreshEnabled(false);
		maxAccounts=AccountSessionManager.get(accountID).getInstanceInfo().getCollectionsMaxItems();
		existingCollectionID=getArguments().getString("collectionID");

		if(existingCollectionID!=null){
			setTitle(R.string.edit_collection_accounts);
			Map<String, CollectionItem> itemsByAccount=getArguments().getParcelableArrayList("collectionItems").stream()
					.map(Parcels::<CollectionItem>unwrap)
					.collect(Collectors.toMap(item->item.accountId, Function.identity(), (a, b)->b));
			onDataLoaded(getArguments().getParcelableArrayList("accounts").stream()
					.map(p->{
						Account account=Parcels.unwrap(p);
						return new AccountViewModelInCollection(account, accountID, getActivity(), itemsByAccount.get(account.id), 0);
					})
					.collect(Collectors.toList()));
			E.register(this);
		}else{
			setTitle(R.string.create_collection);
			setSubtitle(getString(R.string.step_x_of_y, 1, 2));
			onDataLoaded(List.of());
		}
	}

	@Override
	public void onDestroy(){
		super.onDestroy();
		if(existingCollectionID!=null)
			E.unregister(this);
	}

	@Override
	protected void doLoadData(int offset, int count){}

	@Override
	protected void initializeEmptyView(View contentView){
		ViewStub emptyStub=contentView.findViewById(R.id.empty);
		emptyStub.setLayoutResource(R.layout.empty_with_elephant);
		super.initializeEmptyView(contentView);
		TextView emptySecondary=contentView.findViewById(R.id.empty_text_secondary);
		emptySecondary.setText(getResources().getQuantityString(R.plurals.add_up_to_x_accounts, maxAccounts, maxAccounts));
	}

	@Override
	public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState){
		View view=super.onCreateView(inflater, container, savedInstanceState);

		countHeader=new TextView(getActivity());
		countHeader.setTextAppearance(R.style.m3_label_medium);
		countHeader.setTextColor(UiUtils.getThemeColor(getActivity(), R.attr.colorM3OnSurfaceVariant));
		countHeader.setPadding(V.dp(20), 0, V.dp(20), 0);
		countHeaderAdapter=new HideableSingleViewRecyclerAdapter(countHeader);

		buttonBar=view.findViewById(R.id.button_bar);
		nextButton=view.findViewById(R.id.btn_next);
		searchBar=view.findViewById(R.id.search_bar);
		search=view.findViewById(R.id.search);
		OutlineProviders.clipToRoundRect(search, 28);
		search.setOnClickListener(v->{
			Bundle args=UiUtils.makeAccountArgs(accountID);
			ArrayList<String> ids=new ArrayList<>();
			for(AccountViewModel avm:data)
				ids.add(avm.account.id);
			args.putStringArrayList("accountIDs", ids);
			if(existingCollectionID!=null){
				args.putString("collectionID", existingCollectionID);
				Nav.go(getActivity(), AddCollectionMembersFragment.class, args);
			}else{
				Nav.goForResult(getActivity(), AddCollectionMembersFragment.class, args, ADD_ACCOUNTS_RESULT, this);
			}
		});
		updateAccountCount();

		NestedRecyclerScrollView scroller=view.findViewById(R.id.scroller);
		scroller.setScrollableChildSupplier(()->list);
		scroller.setTakePriorityOverChildViews(true);

		list.addItemDecoration(new DividerItemDecoration(getActivity(), R.attr.colorM3Outline, 0.5f, 0, 0, vh->vh instanceof AccountViewHolder));
		nextButton.setOnClickListener(v->onButtonClick());
		if(existingCollectionID!=null)
			buttonBar.setVisibility(View.GONE);

		return view;
	}

	@Override
	protected List<View> getViewsForElevationEffect(){
		ArrayList<View> views=new ArrayList<>(super.getViewsForElevationEffect());
		views.add(searchBar);
		views.add(buttonBar);
		return views;
	}

	@Override
	public void onApplyWindowInsets(WindowInsets insets){
		super.onApplyWindowInsets(existingCollectionID==null ? UiUtils.applyBottomInsetToFixedView(buttonBar, insets) : insets);
	}

	@Override
	public void onFragmentResult(int reqCode, boolean success, Bundle result){
		if(reqCode==ADD_ACCOUNTS_RESULT && success){
			ArrayList<String> removedAccounts=result.getStringArrayList("removedAccounts");
			for(int i=data.size()-1;i>=0;i--){
				AccountViewModel a=data.get(i);
				if(removedAccounts.contains(a.account.id)){
					data.remove(i);
					adapter.notifyItemRemoved(i);
				}
			}

			Parcelable[] addedAccounts=result.getParcelableArray("addedAccounts");
			int prevSize=data.size();
			for(Parcelable p:addedAccounts){
				Account acc=Parcels.unwrap(p);
				data.add(new AccountViewModel(acc, accountID, true, getActivity()));
			}
			adapter.notifyItemRangeInserted(prevSize, addedAccounts.length);
			updateAccountCount();
		}else if(reqCode==CREATE_COLLECTION_RESULT && success){
			Nav.finish(this);
		}
	}

	@Override
	protected AccountViewHolder createViewHolder(){
		return new CollectionAccountViewHolder(this, list, relationships);
	}

	@Override
	protected void onConfigureViewHolder(AccountViewHolder holder){
		super.onConfigureViewHolder(holder);
		holder.setStyle(AccountViewHolder.AccessoryType.CUSTOM_BUTTON, true);
		Button button=holder.getButton();
		button.setText(R.string.remove);
		TypedArray ta=button.getContext().obtainStyledAttributes(R.style.Widget_Mastodon_M3_Button_Outlined, new int[]{android.R.attr.background});
		button.setBackground(ta.getDrawable(0));
		ta.recycle();
		ta=button.getContext().obtainStyledAttributes(R.style.Widget_Mastodon_M3_Button_Outlined, new int[]{android.R.attr.textColor});
		button.setTextColor(ta.getColorStateList(0));
		ta.recycle();

		button.setOnClickListener(v->{
			int pos=holder.getAbsoluteAdapterPosition()-1;
			if(existingCollectionID!=null){
				AlertDialog alert=new M3AlertDialogBuilder(getActivity())
						.setMessage(getString(R.string.collection_confirm_remove_account, holder.getItem().account.getDisplayUsername()))
						.setPositiveButton(R.string.remove, null)
						.setNegativeButton(R.string.cancel, null)
						.show();
				Button removeBtn=alert.getButton(AlertDialog.BUTTON_POSITIVE);
				removeBtn.setOnClickListener(b->{
					AccountViewModelInCollection avm=(AccountViewModelInCollection) holder.getItem();
					new RemoveCollectionItem(existingCollectionID, avm.item.id)
							.setCallback(new Callback<>(){
								@Override
								public void onSuccess(Void result){
									alert.dismiss();
									E.post(new CollectionItemRemovedEvent(accountID, existingCollectionID, avm.account.id));
								}

								@Override
								public void onError(ErrorResponse error){
									error.showToast(getActivity());
								}
							})
							.wrapAlertButtonProgress(alert)
							.exec(accountID);
				});
				removeBtn.setTextColor(UiUtils.getThemeColor(getActivity(), R.attr.colorM3Error));
			}else{
				data.remove(pos);
				adapter.notifyItemRemoved(pos);
				updateAccountCount();
			}
		});
	}

	@Override
	protected RecyclerView.Adapter<?> getAdapter(){
		MergeRecyclerAdapter mergeAdapter=new MergeRecyclerAdapter();
		mergeAdapter.addAdapter(countHeaderAdapter);
		mergeAdapter.addAdapter(super.getAdapter());
		return mergeAdapter;
	}

	@Subscribe
	public void onCollectionItemAdded(CollectionItemAddedEvent ev){
		if(ev.accountID().equals(accountID) && ev.collectionID().equals(existingCollectionID)){
			data.add(new AccountViewModelInCollection(ev.account(), accountID, getActivity(), ev.item(), 0));
			adapter.notifyItemInserted(data.size()-1);
			updateAccountCount();
		}
	}

	@Subscribe
	public void onCollectionItemRemoved(CollectionItemRemovedEvent ev){
		if(ev.accountID().equals(accountID) && ev.collectionID().equals(existingCollectionID)){
			for(int i=0;i<data.size();i++){
				AccountViewModel avm=data.get(i);
				if(avm.account.id.equals(ev.collectionAccountID())){
					data.remove(i);
					adapter.notifyItemRemoved(i);
					updateAccountCount();
					break;
				}
			}
		}
	}

	private void updateAccountCount(){
		countHeaderAdapter.setVisible(!data.isEmpty());
		countHeader.setText(getResources().getQuantityString(R.plurals.collection_x_of_y_accounts, maxAccounts, data.size(), maxAccounts));
		nextButton.setEnabled(!data.isEmpty());
	}

	private void onButtonClick(){
		Bundle args=UiUtils.makeAccountArgs(accountID);
		args.putStringArrayList("accountIDs", data.stream().map(avm->avm.account.id).collect(Collectors.toCollection(ArrayList<String>::new)));
		Nav.goForResult(getActivity(), CreateCollectionDetailsFragment.class, args, CREATE_COLLECTION_RESULT, this);
	}
}
