package org.joinmastodon.android.fragments.collections;

import android.app.AlertDialog;
import android.app.Fragment;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.res.TypedArray;
import android.graphics.Outline;
import android.os.Build;
import android.os.Bundle;
import android.os.Parcelable;
import android.text.SpannableStringBuilder;
import android.text.TextUtils;
import android.view.ContextThemeWrapper;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.ViewTreeObserver;
import android.widget.Button;
import android.widget.PopupMenu;
import android.widget.TextView;

import com.squareup.otto.Subscribe;

import org.joinmastodon.android.E;
import org.joinmastodon.android.GlobalUserPreferences;
import org.joinmastodon.android.R;
import org.joinmastodon.android.api.requests.collections.DeleteCollection;
import org.joinmastodon.android.api.requests.collections.GetCollection;
import org.joinmastodon.android.api.requests.collections.RevokeCollectionItem;
import org.joinmastodon.android.api.session.AccountSessionManager;
import org.joinmastodon.android.events.CollectionDeletedEvent;
import org.joinmastodon.android.events.CollectionItemAddedEvent;
import org.joinmastodon.android.events.CollectionItemRemovedEvent;
import org.joinmastodon.android.events.CollectionUpdatedEvent;
import org.joinmastodon.android.fragments.account_list.BaseAccountListFragment;
import org.joinmastodon.android.fragments.report.ReportReasonChoiceFragment;
import org.joinmastodon.android.model.Account;
import org.joinmastodon.android.model.AccountOrPartial;
import org.joinmastodon.android.model.Relationship;
import org.joinmastodon.android.model.collections.AccountCollection;
import org.joinmastodon.android.model.collections.CollectionItem;
import org.joinmastodon.android.model.collections.CollectionWithAccounts;
import org.joinmastodon.android.model.viewmodel.AccountViewModel;
import org.joinmastodon.android.model.viewmodel.AccountViewModelInCollection;
import org.joinmastodon.android.model.viewmodel.CollectionViewModel;
import org.joinmastodon.android.ui.DividerItemDecoration;
import org.joinmastodon.android.ui.M3AlertDialogBuilder;
import org.joinmastodon.android.ui.OutlineProviders;
import org.joinmastodon.android.ui.sheets.GenericConfirmationSheet;
import org.joinmastodon.android.ui.text.HtmlParser;
import org.joinmastodon.android.ui.text.LinkSpan;
import org.joinmastodon.android.ui.text.NonColoredUnderlinedLinkSpan;
import org.joinmastodon.android.ui.utils.UiUtils;
import org.joinmastodon.android.ui.viewcontrollers.ShareCollectionAlertController;
import org.joinmastodon.android.ui.viewholders.AccountViewHolder;
import org.joinmastodon.android.ui.viewholders.CollectionAccountViewHolder;
import org.parceler.Parcels;

import java.text.Collator;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import me.grishka.appkit.Nav;
import me.grishka.appkit.api.Callback;
import me.grishka.appkit.api.ErrorResponse;
import me.grishka.appkit.api.SimpleCallback;
import me.grishka.appkit.utils.CubicBezierInterpolator;
import me.grishka.appkit.utils.MergeRecyclerAdapter;
import me.grishka.appkit.utils.SingleViewRecyclerAdapter;
import me.grishka.appkit.utils.V;
import me.grishka.appkit.views.UsableRecyclerView;

public class CollectionFragment extends BaseAccountListFragment{
	private String collectionID;
	private MergeRecyclerAdapter mergeAdapter;
	private RecyclerView.Adapter<?> listAdapter;
	private AccountCollection collection;
	private CollectionWithAccounts rawCollection;
	private Account collectionAuthor;
	private CollectionItem selfItem;

	private TextView description, accountCount, title, author, topic;
	private View selfBanner;
	private TextView selfBannerDescription;
	private Button selfBannerRemoveButton;
	private Button sortBtn;
	private PopupMenu sortMenu;
	private SortOrder sortOrder=SortOrder.DATE_ADDED;
	private boolean sensitiveRevealed;
	private View sensitiveBanner;

	public CollectionFragment(){
		addTopPadding=false;
	}

	@Override
	public void onCreate(Bundle savedInstanceState){
		super.onCreate(savedInstanceState);
		collectionID=getArguments().getString("collection");
		setTitle(getArguments().getString("collectionTitle"));
		setHasOptionsMenu(true);
		loadData();
		E.register(this);
	}

	@Override
	public void onDestroy(){
		super.onDestroy();
		E.unregister(this);
	}

	@Override
	public void onViewCreated(View view, Bundle savedInstanceState){
		super.onViewCreated(view, savedInstanceState);
		list.addItemDecoration(new DividerItemDecoration(getActivity(), R.attr.colorM3OutlineVariant, 1, 12, 12, vh->vh instanceof AccountViewHolder));
		list.addOnScrollListener(new RecyclerView.OnScrollListener(){
			private boolean titleVisible=true;

			@Override
			public void onScrolled(@NonNull RecyclerView recyclerView, int dx, int dy){
				View topChild=list.getChildAt(0);
				boolean newTitleVisible=list.getChildAdapterPosition(topChild)==0 && topChild.getTop()>-title.getBottom();
				if(newTitleVisible!=titleVisible){
					titleVisible=newTitleVisible;
					toolbarTitleView.animate().alpha(titleVisible ? 0 : 1).setDuration(250).setInterpolator(CubicBezierInterpolator.DEFAULT).start();
				}
			}
		});
		((UsableRecyclerView)list).setDrawSelectorOnTop(true);
	}

	@Override
	protected void doLoadData(int offset, int count){
		new GetCollection(collectionID)
				.setCallback(new SimpleCallback<>(this){
					@Override
					public void onSuccess(CollectionWithAccounts result){
						rawCollection=result;
						Map<String, Account> accountsByID=result.accounts.stream().collect(Collectors.toMap(a->a.id, Function.identity(), (a, b)->b));
						ArrayList<AccountViewModel> accounts=new ArrayList<>();
						int i=0;
						for(CollectionItem item:result.collection.items){
							Account acc=accountsByID.get(item.accountId);
							if(acc!=null){
								accounts.add(new AccountViewModelInCollection(acc, accountID, getActivity(), item, i++));
							}
						}
						setTitle(result.collection.name);
						collectionAuthor=accountsByID.get(result.collection.accountId);
						collection=result.collection;
						if(collectionAuthor==null)
							throw new IllegalArgumentException("Collection author is unknown");

						String selfID=AccountSessionManager.get(accountID).self.id;
						selfItem=null;
						for(CollectionItem item:collection.items){
							if(item.accountId.equals(selfID)){
								selfItem=item;
								break;
							}
						}

						sensitiveRevealed=false;
						updateHeader();
						sortItems(accounts);
						onDataLoaded(accounts);
						invalidateOptionsMenu();
					}
				})
				.exec(accountID);
	}

	@Override
	protected void onConfigureViewHolder(AccountViewHolder holder){
		super.onConfigureViewHolder(holder);
		holder.setStyle(AccountViewHolder.AccessoryType.BUTTON, true);
		holder.followReferrer="collection";
	}

	@Override
	protected void onBindViewHolder(AccountViewHolder holder){
		super.onBindViewHolder(holder);
	}

	@Override
	protected AccountViewHolder createViewHolder(){
		return new CollectionViewAccountViewHolder(this, list, relationships);
	}

	@Override
	protected RecyclerView.Adapter<?> getAdapter(){
		listAdapter=super.getAdapter();
		mergeAdapter=new MergeRecyclerAdapter();

		View header=LayoutInflater.from(getActivity()).inflate(R.layout.header_collection, list, false);
		title=header.findViewById(R.id.title);
		topic=header.findViewById(R.id.topic);
		description=header.findViewById(R.id.description);
		author=header.findViewById(R.id.author);
		accountCount=header.findViewById(R.id.account_count);
		selfBanner=header.findViewById(R.id.self_banner);
		selfBannerDescription=header.findViewById(R.id.self_banner_description);
		selfBannerRemoveButton=header.findViewById(R.id.self_banner_remove);
		OutlineProviders.clipToOval(header.findViewById(R.id.self_banner_icon));
		OutlineProviders.clipToRoundRect(selfBanner, 12);
		selfBannerRemoveButton.setOnClickListener(v->confirmAndRemoveSelf());

		sortBtn=header.findViewById(R.id.sort);
		sortBtn.setOnClickListener(v->{
			sortMenu.show();
		});
		sortMenu=new PopupMenu(new ContextThemeWrapper(getActivity(), R.style.ThemeOverlay_Mastodon_PopupMenu), sortBtn);
		sortMenu.setOnMenuItemClickListener(item->{
			item.setChecked(true);
			sortOrder=SortOrder.values()[item.getItemId()];
			sortItems(data);
			adapter.notifyItemRangeChanged(0, data.size());
			return true;
		});
		Menu menu=sortMenu.getMenu();
		menu.add(0, 0, 0, R.string.collection_sort_alphabetically);
		menu.add(0, 1, 0, R.string.collection_sort_activity);
		menu.add(0, 2, 0, R.string.collection_sort_followers);
		menu.add(0, 3, 0, R.string.collection_sort_date_added).setChecked(true);
		menu.setGroupCheckable(0, true, true);

		mergeAdapter.addAdapter(new SingleViewRecyclerAdapter(header));

		sensitiveBanner=header.findViewById(R.id.sensitive_banner);
		sensitiveBanner.findViewById(R.id.show).setOnClickListener(v->{
			sensitiveRevealed=true;
			revealSensitive();
		});

		return mergeAdapter;
	}

	@Override
	public void onCreateOptionsMenu(Menu menu, MenuInflater inflater){
		if(!loaded)
			return;
		inflater.inflate(R.menu.collection, menu);
		if(Build.VERSION.SDK_INT>=Build.VERSION_CODES.P && !UiUtils.isEMUI() && !UiUtils.isMagic()){
			menu.setGroupDividerEnabled(true);
		}
		if(AccountSessionManager.getInstance().isSelf(accountID, collectionAuthor)){
			menu.findItem(R.id.block).setVisible(false);
			menu.findItem(R.id.report).setVisible(false);
			UiUtils.makeMenuItemRed(getActivity(), menu.findItem(R.id.delete));
		}else{
			menu.findItem(R.id.delete).setVisible(false);
			UiUtils.makeMenuItemRed(getActivity(), menu.findItem(R.id.report));
			UiUtils.makeMenuItemRed(getActivity(), menu.findItem(R.id.block));
		}
	}

	@Override
	public boolean onOptionsItemSelected(MenuItem item){
		int id=item.getItemId();
		if(id==R.id.copy_link){
			getActivity().getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText(null, collection.url));
			UiUtils.maybeShowTextCopiedToast(getActivity());
		}else if(id==R.id.report){
			Bundle args=new Bundle();
			args.putString("account", accountID);
			args.putParcelable("reportAccount", Parcels.wrap(collectionAuthor));
			args.putString("collectionID", collection.id);
			Nav.go(getActivity(), ReportReasonChoiceFragment.class, args);
		}else if(id==R.id.block){
			UiUtils.confirmToggleBlockUser(getActivity(), accountID, collectionAuthor, false, rel->Nav.finish(this));
		}else if(id==R.id.share){
			HashMap<String, AccountOrPartial> accounts=new HashMap<>();
			accounts.put(collectionAuthor.id, collectionAuthor);
			for(AccountViewModel avm:data)
				accounts.put(avm.account.id, avm.account);
			CollectionViewModel cvm=new CollectionViewModel(collection, accounts);
			new ShareCollectionAlertController(getActivity(), cvm, accountID).show();
		}else if(id==R.id.delete){
			AlertDialog alert=new M3AlertDialogBuilder(getActivity())
					.setTitle(getString(R.string.confirm_delete_collection, collection.name))
					.setMessage(R.string.action_cannot_be_undone)
					.setPositiveButton(R.string.delete, null)
					.setNegativeButton(R.string.cancel, null)
					.show();
			Button button=alert.getButton(AlertDialog.BUTTON_POSITIVE);
			button.setTextColor(UiUtils.getThemeColor(getActivity(), R.attr.colorM3Error));
			button.setOnClickListener(v->{
				new DeleteCollection(collectionID)
						.setCallback(new Callback<>(){
							@Override
							public void onSuccess(Void result){
								E.post(new CollectionDeletedEvent(accountID, collectionID));
								Nav.finish(CollectionFragment.this);
								alert.dismiss();
							}

							@Override
							public void onError(ErrorResponse error){
								error.showToast(getActivity());
							}
						})
						.wrapAlertButtonProgress(alert)
						.exec(accountID);
			});
		}else if(id==R.id.edit_accounts){
			Bundle args=UiUtils.makeAccountArgs(accountID);
			args.putString("collectionID", collectionID);
			args.putParcelableArrayList("accounts", (ArrayList<? extends Parcelable>) data.stream()
					.map(avm->Parcels.wrap(avm.account)).collect(Collectors.toCollection(ArrayList<Parcelable>::new)));
			args.putParcelableArrayList("collectionItems", (ArrayList<? extends Parcelable>) data.stream()
					.map(avm->Parcels.wrap(((AccountViewModelInCollection)avm).item)).collect(Collectors.toCollection(ArrayList<Parcelable>::new)));
			Nav.go(getActivity(), CreateCollectionAccountListFragment.class, args);
		}else if(id==R.id.edit_details){
			Bundle args=UiUtils.makeAccountArgs(accountID);
			args.putParcelable("collection", Parcels.wrap(collection));
			Nav.go(getActivity(), CreateCollectionDetailsFragment.class, args);
		}
		return true;
	}

	@Override
	protected void onUpdateToolbar(){
		super.onUpdateToolbar();
		list.getViewTreeObserver().addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener(){
			@Override
			public boolean onPreDraw(){
				list.getViewTreeObserver().removeOnPreDrawListener(this);
				toolbarTitleView.setAlpha(list.getChildCount()==0 || (list.getChildAdapterPosition(list.getChildAt(0))==0 && list.getChildAt(0).getTop()>-title.getBottom()) ? 0 : 1);
				return true;
			}
		});
	}

	@Subscribe
	public void onCollectionItemAdded(CollectionItemAddedEvent ev){
		if(ev.accountID().equals(accountID) && ev.collectionID().equals(collectionID)){
			int maxIndex=0;
			for(AccountViewModel avm:data){
				maxIndex=Math.max(maxIndex, ((AccountViewModelInCollection)avm).initialIndex);
			}
			data.add(new AccountViewModelInCollection(ev.account(), accountID, getActivity(), ev.item(), maxIndex+1));
			adapter.notifyItemInserted(data.size()-1);
			updateHeader();
			sortItems(data);
		}
	}

	@Subscribe
	public void onCollectionItemRemoved(CollectionItemRemovedEvent ev){
		if(ev.accountID().equals(accountID) && ev.collectionID().equals(collectionID)){
			for(int i=0;i<data.size();i++){
				AccountViewModel avm=data.get(i);
				if(avm.account.id.equals(ev.collectionAccountID())){
					data.remove(i);
					adapter.notifyItemRemoved(i);
					updateHeader();
					sortItems(data);
					break;
				}
			}
		}
	}

	@Subscribe
	public void onCollectionUpdated(CollectionUpdatedEvent ev){
		if(ev.accountID().equals(accountID) && ev.collection().id.equals(collectionID)){
			collection=ev.collection();
			updateHeader();
		}
	}

	private void updateHeader(){
		title.setText(collection.name);
		if(TextUtils.isEmpty(collection.description)){
			description.setVisibility(View.GONE);
		}else{
			description.setVisibility(View.VISIBLE);
			description.setText(collection.description);
		}
		String template=getString(R.string.collection_by_author, "{a}");
		SpannableStringBuilder authorStr=new SpannableStringBuilder(template);
		int authorIndex=template.indexOf("{a}");
		NonColoredUnderlinedLinkSpan span=new NonColoredUnderlinedLinkSpan(collectionAuthor.id, null, LinkSpan.Type.MENTION, accountID, collectionAuthor, null);
		if(authorIndex==-1){
			authorStr=new SpannableStringBuilder(collectionAuthor.getDisplayUsername());
			authorStr.setSpan(span, 0, authorStr.length(), 0);
		}else{
			String username=collectionAuthor.getDisplayUsername();
			authorStr.replace(authorIndex, authorIndex+3, username);
			authorStr.setSpan(span, authorIndex, authorIndex+username.length(), 0);
		}
		author.setText(authorStr);
		accountCount.setText(getResources().getQuantityString(R.plurals.x_accounts, collection.itemCount, collection.itemCount));

		if(collection.tag!=null){
			topic.setVisibility(View.VISIBLE);
			topic.setText("#"+collection.tag.name);
		}else{
			topic.setVisibility(View.GONE);
		}

		if(selfItem!=null){
			selfBanner.setVisibility(View.VISIBLE);
			String descr=getString(R.string.collection_author_added_you, collectionAuthor.displayName, UiUtils.formatDateLong(selfItem.createdAt.atZone(ZoneId.systemDefault())));
			if(GlobalUserPreferences.customEmojiInNames)
				HtmlParser.setTextWithCustomEmoji(selfBannerDescription, descr, collectionAuthor.emojis);
			else
				selfBannerDescription.setText(descr);
		}else{
			selfBanner.setVisibility(View.GONE);
		}

		if(collection.sensitive && !sensitiveRevealed){
			sensitiveBanner.setVisibility(View.VISIBLE);
			author.setVisibility(View.GONE);
			description.setVisibility(View.GONE);
			sortBtn.setVisibility(View.GONE);
			if(mergeAdapter.getAdapterCount()==2)
				mergeAdapter.removeAdapter(listAdapter);
		}else{
			revealSensitive();
		}
	}

	private void revealSensitive(){
		sensitiveBanner.setVisibility(View.GONE);
		author.setVisibility(View.VISIBLE);
		if(description.length()>0)
			description.setVisibility(View.VISIBLE);
		sortBtn.setVisibility(View.VISIBLE);
		if(mergeAdapter.getAdapterCount()==1)
			mergeAdapter.addAdapter(listAdapter);
	}

	private void sortItems(List<AccountViewModel> items){
		items.sort(switch(sortOrder){
			case ALPHABETICAL -> Comparator.comparing(avm->avm.account.displayName, Collator.getInstance());
			case ACTIVITY -> Comparator.<AccountViewModel, LocalDate>comparing(avm->avm.account.lastStatusAt==null ? LocalDate.MIN : avm.account.lastStatusAt).reversed();
			case FOLLOWERS -> Comparator.<AccountViewModel>comparingLong(avm->avm.account.followersCount).reversed();
			case DATE_ADDED -> Comparator.comparingInt(avm->((AccountViewModelInCollection)avm).initialIndex);
		});
	}

	private void confirmAndRemoveSelf(){
		if(selfItem==null)
			return;
		GenericConfirmationSheet sheet=new GenericConfirmationSheet(getActivity());
		sheet.setTitleText(getString(R.string.confirm_remove_self_from_collection_title, collection.name))
				.setContentText(R.string.confirm_remove_self_from_collection)
				.setPrimaryButton(R.string.remove_self_from_collection, ()->{
					sheet.setPrimaryButtonProgressVisible(true);
					new RevokeCollectionItem(collectionID, selfItem.id)
							.setCallback(new Callback<>(){
								@Override
								public void onSuccess(Void result){
									if(getActivity()==null)
										return;

									sheet.dismiss();
									removeOwnAccountFromList();
								}

								@Override
								public void onError(ErrorResponse error){
									if(getActivity()==null)
										return;
									error.showToast(getActivity());
									sheet.setPrimaryButtonProgressVisible(false);
								}
							})
							.exec(accountID);
				});
		sheet.show();
	}

	private void removeOwnAccountFromList(){
		String selfID=AccountSessionManager.get(accountID).self.id;
		for(int i=0;i<data.size();i++){
			if(selfID.equals(data.get(i).account.id)){
				data.remove(i);
				listAdapter.notifyItemRemoved(i);
				collection.itemCount--;
				collection.items.remove(selfItem);
				selfItem=null;
				updateHeader();
				break;
			}
		}
	}

	private class CollectionViewAccountViewHolder extends CollectionAccountViewHolder{
		public CollectionViewAccountViewHolder(Fragment fragment, ViewGroup list, Map<String, Relationship> relationships){
			super(fragment, list, relationships);
			itemView.setPadding(V.dp(12), itemView.getPaddingTop(), V.dp(12), itemView.getPaddingBottom());
			ViewGroup.MarginLayoutParams lp=(ViewGroup.MarginLayoutParams) itemView.getLayoutParams();
			lp.leftMargin=lp.rightMargin=V.dp(16);
			itemView.setBackgroundColor(UiUtils.alphaBlendThemeColors(getActivity(), R.attr.colorM3Surface, R.attr.colorM3Primary, 0.05f));
			itemView.setClipToOutline(true);
			itemView.setOutlineProvider(new ViewOutlineProvider(){
				final int radius=V.dp(16);

				@Override
				public void getOutline(View view, Outline outline){
					int pos=mergeAdapter.getAdapterPosition(getAbsoluteAdapterPosition());
					if(data.size()==1){
						outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), radius);
					}else if(pos==0){
						outline.setRoundRect(0, 0, view.getWidth(), view.getHeight()+radius, radius);
					}else if(pos==data.size()-1){
						outline.setRoundRect(0, -radius, view.getWidth(), view.getHeight(), radius);
					}else{
						outline.setRect(0, 0, view.getWidth(), view.getHeight());
					}
				}
			});
		}

		@Override
		public void bindRelationship(){
			if(AccountSessionManager.getInstance().isSelf(accountID, item.account)){
				button.setVisibility(View.VISIBLE);
				button.setText(R.string.remove_self_from_collection);
				TypedArray ta=button.getContext().obtainStyledAttributes(R.style.Widget_Mastodon_M3_Button_Tonal, new int[]{android.R.attr.background});
				button.setBackground(ta.getDrawable(0));
				ta.recycle();
				ta=button.getContext().obtainStyledAttributes(R.style.Widget_Mastodon_M3_Button_Tonal, new int[]{android.R.attr.textColor});
				button.setTextColor(ta.getColorStateList(0));
				ta.recycle();
			}else{
				super.bindRelationship();
			}
		}

		@Override
		protected void onButtonClick(View v){
			if(AccountSessionManager.getInstance().isSelf(accountID, item.account)){
				confirmAndRemoveSelf();
			}else{
				super.onButtonClick(v);
			}
		}
	}

	private enum SortOrder{
		ALPHABETICAL,
		ACTIVITY,
		FOLLOWERS,
		DATE_ADDED
	}
}
