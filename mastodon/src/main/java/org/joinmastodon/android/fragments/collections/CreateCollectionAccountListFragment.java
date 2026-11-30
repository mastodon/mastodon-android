package org.joinmastodon.android.fragments.collections;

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

import org.joinmastodon.android.R;
import org.joinmastodon.android.api.session.AccountSessionManager;
import org.joinmastodon.android.fragments.account_list.AddCollectionMembersFragment;
import org.joinmastodon.android.fragments.account_list.BaseAccountListFragment;
import org.joinmastodon.android.model.Account;
import org.joinmastodon.android.model.viewmodel.AccountViewModel;
import org.joinmastodon.android.ui.DividerItemDecoration;
import org.joinmastodon.android.ui.OutlineProviders;
import org.joinmastodon.android.ui.utils.HideableSingleViewRecyclerAdapter;
import org.joinmastodon.android.ui.utils.UiUtils;
import org.joinmastodon.android.ui.viewholders.AccountViewHolder;
import org.joinmastodon.android.ui.viewholders.CollectionAccountViewHolder;
import org.joinmastodon.android.ui.views.NestedRecyclerScrollView;
import org.parceler.Parcels;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

import androidx.recyclerview.widget.RecyclerView;
import me.grishka.appkit.Nav;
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

	@Override
	public void onCreate(Bundle savedInstanceState){
		super.onCreate(savedInstanceState);
		setLayout(R.layout.fragment_create_collection_accounts);
		setTitle(R.string.create_collection);
		setSubtitle(getString(R.string.step_x_of_y, 1, 2));
		setEmptyText(R.string.create_collection_accounts_empty);
		setRefreshEnabled(false);
		maxAccounts=AccountSessionManager.get(accountID).getInstanceInfo().getCollectionsMaxItems();
		onDataLoaded(List.of());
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
			Nav.goForResult(getActivity(), AddCollectionMembersFragment.class, args, ADD_ACCOUNTS_RESULT, this);
		});
		updateAccountCount();

		NestedRecyclerScrollView scroller=view.findViewById(R.id.scroller);
		scroller.setScrollableChildSupplier(()->list);
		scroller.setTakePriorityOverChildViews(true);

		list.addItemDecoration(new DividerItemDecoration(getActivity(), R.attr.colorM3Outline, 0.5f, 0, 0, vh->vh instanceof AccountViewHolder));
		nextButton.setOnClickListener(v->onButtonClick());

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
		super.onApplyWindowInsets(UiUtils.applyBottomInsetToFixedView(buttonBar, insets));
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
			data.remove(pos);
			adapter.notifyItemRemoved(pos);
			updateAccountCount();
		});
	}

	@Override
	protected RecyclerView.Adapter<?> getAdapter(){
		MergeRecyclerAdapter mergeAdapter=new MergeRecyclerAdapter();
		mergeAdapter.addAdapter(countHeaderAdapter);
		mergeAdapter.addAdapter(super.getAdapter());
		return mergeAdapter;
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
