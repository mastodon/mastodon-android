package org.joinmastodon.android.fragments.collections;

import android.os.Build;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewStub;
import android.view.ViewTreeObserver;
import android.view.WindowInsets;
import android.widget.ImageButton;
import android.widget.TextView;

import com.squareup.otto.Subscribe;

import org.joinmastodon.android.E;
import org.joinmastodon.android.R;
import org.joinmastodon.android.api.MastodonAPIRequest;
import org.joinmastodon.android.api.requests.collections.GetAccountCollections;
import org.joinmastodon.android.api.requests.collections.GetCollectionsFeaturingAccount;
import org.joinmastodon.android.api.session.AccountSessionManager;
import org.joinmastodon.android.events.CollectionCreatedEvent;
import org.joinmastodon.android.events.CollectionDeletedEvent;
import org.joinmastodon.android.events.CollectionItemAddedEvent;
import org.joinmastodon.android.events.CollectionItemRemovedEvent;
import org.joinmastodon.android.events.CollectionUpdatedEvent;
import org.joinmastodon.android.model.AccountOrPartial;
import org.joinmastodon.android.model.collections.AccountCollections;
import org.joinmastodon.android.model.collections.CollectionItem;
import org.joinmastodon.android.model.viewmodel.CollectionViewModel;
import org.joinmastodon.android.ui.OutlineProviders;
import org.joinmastodon.android.ui.utils.UiUtils;
import org.joinmastodon.android.ui.views.NestedRecyclerScrollView;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

import me.grishka.appkit.Nav;
import me.grishka.appkit.views.FragmentRootLinearLayout;

public class OwnCollectionListFragment extends CollectionListFragment{
	private View ownTab, featuringTab;
	private boolean showOwn=true;
	private TextView emptySecondary;
	private ImageButton fab;
	private FragmentRootLinearLayout rootView;
	private View tabBar;

	@Override
	public void onCreate(Bundle savedInstanceState){
		super.onCreate(savedInstanceState);
		profileAccount=AccountSessionManager.get(accountID).self;
		setLayout(R.layout.fragment_own_collections);
		setListLayoutId(R.layout.recycler_fragment_with_fab);

		setTitle(R.string.profile_collections);
		setEmptyButtonText(R.string.create_collection);
		loadData();
		E.register(this);
	}

	@Override
	public void onDestroy(){
		E.unregister(this);
		super.onDestroy();
	}

	@Override
	protected MastodonAPIRequest<AccountCollections> getRequest(int offset, int count){
		return showOwn ? new GetAccountCollections(profileAccount.id, offset, count) : new GetCollectionsFeaturingAccount(profileAccount.id, offset, count);
	}

	@Override
	protected void onDataLoaded(List<CollectionViewModel> d, boolean more){
		super.onDataLoaded(d, more);
		updateEmptyState();
	}

	@Override
	public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState){
		View view=super.onCreateView(inflater, container, savedInstanceState);

		ownTab=view.findViewById(R.id.collections_own_tab);
		featuringTab=view.findViewById(R.id.collections_featuring_tab);
		ownTab.setOnClickListener(this::onTabClick);
		featuringTab.setOnClickListener(this::onTabClick);
		(showOwn ? ownTab : featuringTab).setSelected(true);

		OutlineProviders.clipToRoundRect(view.findViewById(R.id.tabbar_inner), 20);

		fab=view.findViewById(R.id.fab);
		fab.setOnClickListener(v->startCreateCollectionFragment());
		fab.setImageResource(R.drawable.ic_phosphor_plus_light);
		fab.setContentDescription(getString(R.string.create_collection));

		tabBar=view.findViewById(R.id.tabbar);
		NestedRecyclerScrollView scroller=view.findViewById(R.id.scroller);
		scroller.setScrollableChildSupplier(()->list);
		scroller.setTakePriorityOverChildViews(true);
		scroller.setOnScrollChangeListener((v, scrollX, scrollY, oldScrollX, oldScrollY)->{
			fab.setTranslationY(scrollY-getToolbar().getHeight()-tabBar.getHeight());
		});
		scroller.getViewTreeObserver().addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener(){
			@Override
			public boolean onPreDraw(){
				scroller.getViewTreeObserver().removeOnPreDrawListener(this);
				fab.setTranslationY(scroller.getScrollY()-getToolbar().getHeight()-tabBar.getHeight());
				return true;
			}
		});

		rootView=(FragmentRootLinearLayout) view;
		updateEmptyState();
		return view;
	}

	@Override
	protected void initializeEmptyView(View contentView){
		ViewStub emptyStub=contentView.findViewById(R.id.empty);
		emptyStub.setLayoutResource(R.layout.empty_with_elephant);
		super.initializeEmptyView(contentView);
		emptySecondary=contentView.findViewById(R.id.empty_text_secondary);
		emptyButton.setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.ic_phosphor_plus_light, 0, 0, 0);
	}

	@Override
	protected void onEmptyViewBtnClick(){
		startCreateCollectionFragment();
	}

	@Override
	public void onApplyWindowInsets(WindowInsets insets){
		UiUtils.applyBottomInsetToFAB(fab, insets);
		if(Build.VERSION.SDK_INT>=29 && insets.getTappableElementInsets().bottom==0){
			list.setPadding(0, 0, 0, insets.getSystemWindowInsetBottom());
			emptyView.setPadding(0, 0, 0, insets.getSystemWindowInsetBottom());
			progress.setPadding(0, 0, 0, insets.getSystemWindowInsetBottom());
			insets=insets.inset(0, 0, 0, insets.getSystemWindowInsetBottom());
		}else{
			list.setPadding(0, 0, 0, 0);
		}
		rootView.onApplyWindowInsets(insets);
	}

	@Override
	protected List<View> getViewsForElevationEffect(){
		ArrayList<View> views=new ArrayList<>(super.getViewsForElevationEffect());
		views.add(tabBar);
		return views;
	}

	@Subscribe
	public void onCollectionCreated(CollectionCreatedEvent ev){
		if(showOwn && ev.accountID().equals(accountID) && loaded){
			CollectionViewModel cvm=new CollectionViewModel(ev.collection(), (Map<String, AccountOrPartial>)(Object) extraAccountsForCollections);
			data.add(0, cvm);
			adapter.notifyItemInserted(0);
			HashSet<String> needAccounts=new HashSet<>();
			int i=0;
			for(CollectionItem item:cvm.collection.items){
				needAccounts.add(item.accountId);
				i++;
				if(i==4)
					break;
			}
			needAccounts.removeAll(extraAccountsForCollections.keySet());
			if(!needAccounts.isEmpty())
				loadAccountsForCollections(needAccounts);
		}
	}

	@Subscribe
	public void onCollectionUpdated(CollectionUpdatedEvent ev){
		if(ev.accountID().equals(accountID) && loaded){
			for(int i=0;i<data.size();i++){
				if(data.get(i).collection.id.equals(ev.collection().id)){
					CollectionViewModel cvm=new CollectionViewModel(ev.collection(), (Map<String, AccountOrPartial>)(Object) extraAccountsForCollections);
					data.set(i, cvm);
					adapter.notifyItemChanged(i);
					break;
				}
			}
		}
	}

	@Subscribe
	public void onCollectionDeleted(CollectionDeletedEvent ev){
		if(showOwn && ev.accountID().equals(accountID) && loaded){
			for(int i=0;i<data.size();i++){
				if(data.get(i).collection.id.equals(ev.collectionID())){
					data.remove(i);
					adapter.notifyItemRemoved(i);
					break;
				}
			}
		}
	}

	@Subscribe
	public void onCollectionItemAdded(CollectionItemAddedEvent ev){
		if(ev.accountID().equals(accountID)){
			for(int i=0;i<data.size();i++){
				CollectionViewModel cvm=data.get(i);
				if(cvm.collection.id.equals(ev.collectionID())){
					cvm.collection.items.add(ev.item());
					cvm.collection.itemCount=cvm.collection.items.size();
					cvm.updateAccounts(Map.of(ev.account().id, ev.account()));
					extraAccountsForCollections.put(ev.account().id, ev.account());
					cvm.updateAccounts((Map<String, AccountOrPartial>)(Object) extraAccountsForCollections);
					adapter.notifyItemChanged(i);
					imgLoader.forceUpdateImages();
					break;
				}
			}
		}
	}

	@Subscribe
	public void onCollectionItemRemoved(CollectionItemRemovedEvent ev){
		if(ev.accountID().equals(accountID)){
			for(int i=0;i<data.size();i++){
				CollectionViewModel cvm=data.get(i);
				if(cvm.collection.id.equals(ev.collectionID())){
					cvm.collection.items.removeIf(ci->ci.accountId.equals(ev.collectionAccountID()));
					cvm.collection.itemCount=cvm.collection.items.size();
					cvm.updateAccounts((Map<String, AccountOrPartial>)(Object) extraAccountsForCollections);
					adapter.notifyItemChanged(i);
					imgLoader.forceUpdateImages();
					break;
				}
			}
		}
	}

	private void updateEmptyState(){
		setEmptyText(showOwn ? R.string.own_collections_empty : R.string.featuring_collections_empty);
		emptySecondary.setText(showOwn ? R.string.own_collections_empty_description : R.string.featuring_collections_empty_description);
		setEmptyButtonVisible(showOwn);
		fab.setVisibility(showOwn && !data.isEmpty() ? View.VISIBLE : View.GONE);
	}

	private void onTabClick(View v){
		boolean newOwn=v.getId()==R.id.collections_own_tab;
		if(newOwn==showOwn)
			return;
		showOwn=newOwn;
		ownTab.setSelected(showOwn);
		featuringTab.setSelected(!showOwn);
		showProgress();
		refreshing=true;
		loadData();
	}

	private void startCreateCollectionFragment(){
		Nav.go(getActivity(), CreateCollectionAccountListFragment.class, UiUtils.makeAccountArgs(accountID));
	}
}
