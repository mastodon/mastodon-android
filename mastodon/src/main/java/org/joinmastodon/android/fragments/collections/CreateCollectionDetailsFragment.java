package org.joinmastodon.android.fragments.collections;

import android.app.AlertDialog;
import android.os.Bundle;
import android.text.InputFilter;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.RadioButton;
import android.widget.TextView;

import org.joinmastodon.android.E;
import org.joinmastodon.android.R;
import org.joinmastodon.android.api.requests.collections.CreateCollection;
import org.joinmastodon.android.api.requests.collections.UpdateCollection;
import org.joinmastodon.android.api.session.AccountSessionManager;
import org.joinmastodon.android.events.CollectionCreatedEvent;
import org.joinmastodon.android.events.CollectionUpdatedEvent;
import org.joinmastodon.android.fragments.MastodonToolbarFragment;
import org.joinmastodon.android.model.Instance;
import org.joinmastodon.android.model.collections.AccountCollection;
import org.joinmastodon.android.model.collections.WrappedCollection;
import org.joinmastodon.android.ui.M3AlertDialogBuilder;
import org.joinmastodon.android.ui.utils.SimpleTextWatcher;
import org.joinmastodon.android.ui.utils.UiUtils;
import org.joinmastodon.android.ui.viewcontrollers.ComposeLanguageAlertViewController;
import org.joinmastodon.android.ui.views.CheckableRelativeLayout;
import org.joinmastodon.android.ui.views.FloatingHintEditTextLayout;
import org.joinmastodon.android.utils.ElevationOnScrollListener;
import org.parceler.Parcels;

import java.util.Locale;

import me.grishka.appkit.Nav;
import me.grishka.appkit.api.Callback;
import me.grishka.appkit.api.ErrorResponse;
import me.grishka.appkit.views.FragmentRootLinearLayout;

public class CreateCollectionDetailsFragment extends MastodonToolbarFragment{
	private String accountID;

	private Button btn;
	private View buttonBar;
	private ElevationOnScrollListener onScrollListener;

	private EditText nameField, descriptionField, topicField;
	private TextView languageButton;
	private FloatingHintEditTextLayout nameFieldWrap, descriptionFieldWrap, topicFieldWrap, languageWrap;
	private CheckableRelativeLayout visibilityPublic, visibilityUnlisted, sensitiveButton;

	private ComposeLanguageAlertViewController.SelectedOption selectedLanguage;
	private boolean discoverable=true, sensitive;
	private AccountCollection existingCollection;

	@Override
	public void onCreate(Bundle savedInstanceState){
		super.onCreate(savedInstanceState);
		setRetainInstance(true);
		if(getArguments().containsKey("collection")){
			existingCollection=Parcels.unwrap(getArguments().getParcelable("collection"));
			discoverable=existingCollection.discoverable;
			sensitive=existingCollection.sensitive;
			if(existingCollection.language!=null)
				selectedLanguage=new ComposeLanguageAlertViewController.SelectedOption(-1, Locale.forLanguageTag(existingCollection.language), null);
			setTitle(R.string.edit_collection_details);
		}else{
			setTitle(R.string.create_collection);
			setSubtitle(getString(R.string.step_x_of_y, 2, 2));
		}
		accountID=getArguments().getString("account");
	}

	@Override
	public View onCreateContentView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState){
		View view=inflater.inflate(R.layout.fragment_create_collection_details, container, false);

		btn=view.findViewById(R.id.btn_next);
		btn.setOnClickListener(v->onButtonClick());
		buttonBar=view.findViewById(R.id.button_bar);

		nameField=view.findViewById(R.id.name);
		nameFieldWrap=view.findViewById(R.id.name_wrap);
		descriptionField=view.findViewById(R.id.description);
		descriptionFieldWrap=view.findViewById(R.id.description_wrap);
		topicField=view.findViewById(R.id.topic);
		topicFieldWrap=view.findViewById(R.id.topic_wrap);
		languageButton=view.findViewById(R.id.language);
		languageWrap=view.findViewById(R.id.language_wrap);

		Instance instance=AccountSessionManager.get(accountID).getInstanceInfo();
		int nameMaxLength=instance.getCollectionsMaxNameLength();
		int descriptionMaxLength=instance.getCollectionsMaxDescriptionLength();
		nameFieldWrap.setErrorTextAsDescription(getResources().getQuantityString(R.plurals.x_characters_limit, nameMaxLength, nameMaxLength));
		nameField.setFilters(new InputFilter[]{new InputFilter.LengthFilter(nameMaxLength)});
		descriptionFieldWrap.setErrorTextAsDescription(getResources().getQuantityString(R.plurals.x_characters_limit, descriptionMaxLength, descriptionMaxLength));
		descriptionField.setFilters(new InputFilter[]{new InputFilter.LengthFilter(descriptionMaxLength)});
		topicFieldWrap.setErrorTextAsDescription(getString(R.string.create_collection_topic_explanation));
		languageButton.setOnClickListener(v->onLanguageClick());
		nameField.addTextChangedListener(new SimpleTextWatcher(e->updateButtonState()));

		visibilityPublic=view.findViewById(R.id.visibility_public);
		visibilityUnlisted=view.findViewById(R.id.visibility_unlisted);
		((ImageView)visibilityPublic.findViewById(R.id.icon)).setImageDrawable(new RadioButton(getActivity()).getButtonDrawable());
		((ImageView)visibilityUnlisted.findViewById(R.id.icon)).setImageDrawable(new RadioButton(getActivity()).getButtonDrawable());
		visibilityPublic.setOnClickListener(this::onVisibilityOptionClick);
		visibilityUnlisted.setOnClickListener(this::onVisibilityOptionClick);
		visibilityPublic.setChecked(discoverable);
		visibilityUnlisted.setChecked(!discoverable);

		sensitiveButton=view.findViewById(R.id.sensitive);
		((ImageView)sensitiveButton.findViewById(R.id.icon)).setImageDrawable(new CheckBox(getActivity()).getButtonDrawable());
		sensitiveButton.setOnClickListener(v->{
			sensitive=!sensitive;
			sensitiveButton.setChecked(sensitive);
		});
		sensitiveButton.setChecked(sensitive);
		if(selectedLanguage!=null)
			languageButton.setText(selectedLanguage.locale.getDisplayLanguage(Locale.getDefault()));

		if(existingCollection!=null){
			btn.setText(R.string.save);
			nameField.setText(existingCollection.name);
			descriptionField.setText(existingCollection.description);
			if(existingCollection.tag!=null)
				topicField.setText(existingCollection.tag.name);
		}

		return view;
	}

	@Override
	public void onApplyWindowInsets(WindowInsets insets){
		super.onApplyWindowInsets(UiUtils.applyBottomInsetToFixedView(buttonBar, insets));
	}

	@Override
	public void onViewCreated(View view, Bundle savedInstanceState){
		super.onViewCreated(view, savedInstanceState);
		view.findViewById(R.id.scroller).setOnScrollChangeListener(onScrollListener=new ElevationOnScrollListener((FragmentRootLinearLayout) view, buttonBar, getToolbar()));
		updateButtonState();
	}

	@Override
	protected void onUpdateToolbar(){
		super.onUpdateToolbar();
		if(onScrollListener!=null){
			onScrollListener.setViews(buttonBar, getToolbar());
		}
	}

	private void onButtonClick(){
		String descr=descriptionField.getText().toString();
		String topic=topicField.getText().toString();
		if(existingCollection!=null){
			new UpdateCollection(existingCollection.id, nameField.getText().toString(), TextUtils.isEmpty(descr) ? null : descr, selectedLanguage==null ? null : selectedLanguage.locale.toLanguageTag(),
					TextUtils.isEmpty(topic) ? null : topic, sensitive, discoverable, getArguments().getStringArrayList("accountIDs"))
					.setCallback(new Callback<>(){
						@Override
						public void onSuccess(WrappedCollection result){
							E.post(new CollectionUpdatedEvent(accountID, result.collection));
							Nav.finish(CreateCollectionDetailsFragment.this);
						}

						@Override
						public void onError(ErrorResponse error){
							if(getActivity()==null)
								return;
							error.showToast(getActivity());
						}
					})
					.wrapProgress(getActivity(), R.string.loading, true)
					.exec(accountID);
		}else{
			new CreateCollection(nameField.getText().toString(), TextUtils.isEmpty(descr) ? null : descr, selectedLanguage==null ? null : selectedLanguage.locale.toLanguageTag(),
					TextUtils.isEmpty(topic) ? null : topic, sensitive, discoverable, getArguments().getStringArrayList("accountIDs"))
					.setCallback(new Callback<>(){
						@Override
						public void onSuccess(WrappedCollection result){
							E.post(new CollectionCreatedEvent(accountID, result.collection));
							setResult(true, null);
							Nav.finish(CreateCollectionDetailsFragment.this);
						}

						@Override
						public void onError(ErrorResponse error){
							if(getActivity()==null)
								return;
							error.showToast(getActivity());
						}
					})
					.wrapProgress(getActivity(), R.string.loading, true)
					.exec(accountID);
		}
	}

	private void onLanguageClick(){
		// TODO make the language unselected by default in the alert
		ComposeLanguageAlertViewController vc=new ComposeLanguageAlertViewController(getActivity(), null, selectedLanguage, null);
		AlertDialog.Builder builder=new M3AlertDialogBuilder(getActivity())
				.setTitle(R.string.language)
				.setView(vc.getView())
				.setPositiveButton(R.string.cancel, null);
		if(selectedLanguage!=null){
			builder.setNeutralButton(R.string.clear, (d, which)->{
				selectedLanguage=null;
				languageButton.setText("");
			});
		}
		AlertDialog dlg=builder.show();
		vc.setSelectionListener(opt->{
			selectedLanguage=opt;
			languageButton.setText(opt.locale.getDisplayLanguage(Locale.getDefault()));
			dlg.dismiss();
		});
	}

	private void onVisibilityOptionClick(View v){
		discoverable=v.getId()==R.id.visibility_public;
		visibilityPublic.setChecked(discoverable);
		visibilityUnlisted.setChecked(!discoverable);
	}

	private void updateButtonState(){
		btn.setEnabled(nameField.length()>0);
	}
}
