package org.joinmastodon.android.model;

import android.text.TextUtils;

import com.google.gson.annotations.SerializedName;

import org.joinmastodon.android.api.ObjectValidationException;
import org.joinmastodon.android.api.RequiredField;
import org.joinmastodon.android.model.catalog.CatalogInstance;
import org.parceler.Parcel;

import java.net.IDN;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public abstract class Instance extends BaseModel{
	/**
	 * The title of the website.
	 */
	@RequiredField
	public String title;
	/**
	 * Admin-defined description of the Mastodon site.
	 */
	@RequiredField
	public String description;
	/**
	 * The version of Mastodon installed on the instance.
	 */
	@RequiredField
	public String version;
	/**
	 * Primary languages of the website and its staff.
	 */
//	@RequiredField
	public List<String> languages;


	public List<Rule> rules;
	public Configuration configuration;

	// non-standard field in some Mastodon forks
	public int maxTootChars;

	public String usernameDomain;

	@Override
	public void postprocess() throws ObjectValidationException{
		super.postprocess();
		if(rules==null)
			rules=Collections.emptyList();
		if(usernameDomain==null) // will be non-null for deserialization from local database
			usernameDomain=getDomain();
	}

	public CatalogInstance toCatalogInstance(){
		CatalogInstance ci=new CatalogInstance();
		ci.domain=getDomain();
		ci.normalizedDomain=IDN.toUnicode(getDomain());
		ci.description=description.trim();
		if(languages!=null && !languages.isEmpty()){
			ci.language=languages.get(0);
			ci.languages=languages;
		}else{
			ci.languages=List.of();
			ci.language="unknown";
		}
		ci.proxiedThumbnail=getThumbnailURL();
//		if(stats!=null)
//			ci.totalUsers=stats.userCount;
		return ci;
	}

	public abstract String getDomain();
	public abstract Account getContactAccount();
	public abstract String getContactEmail();
	public abstract boolean areRegistrationsOpen();
	public abstract boolean isSignupReasonRequired();
	public abstract boolean areInvitesEnabled();
	public abstract String getThumbnailURL();
	public abstract int getVersion();
	public abstract long getApiVersion(String name);

	public long getApiVersion(){
		return getApiVersion("mastodon");
	}

	public boolean areStatusTranslationsEnabled(){
		return configuration!=null && configuration.translation!=null && configuration.translation.enabled;
	}

	// region API compatibility helpers

	public boolean supportsQuotePostAuthoring(){
		return getApiVersion()>=7;
	}

	public boolean supportsGettingFeaturedAccounts(){
		return getApiVersion()>=6;
	}

	public boolean supportsNewProfileEditingEndpoints(){
		return getApiVersion()>=8;
	}

	public boolean supportsOAuthPKCE(){
		return getApiVersion()>=3;
	}

	public boolean supportsCollections(){
		return getApiVersion()>=10;
	}

	// endregion

	public String getVapidPublicKey(){
		if(configuration!=null && configuration.vapid!=null && !TextUtils.isEmpty(configuration.vapid.publicKey))
			return configuration.vapid.publicKey.replace("=", "");
		return null;
	}

	public String getPrivacyPolicyURL(){
		if(configuration!=null && configuration.urls!=null && !TextUtils.isEmpty(configuration.urls.privacyPolicy))
			return configuration.urls.privacyPolicy;
		return "https://"+getDomain()+"/privacy-policy";
	}

	public String getTermsOfServiceURL(){
		if(configuration!=null && configuration.urls!=null && !TextUtils.isEmpty(configuration.urls.privacyPolicy))
			return configuration.urls.termsOfService;
		return "https://"+getDomain()+"/terms-of-service";
	}

	public int getCollectionsMaxItems(){
		if(configuration!=null && configuration.collections!=null && configuration.collections.maxItems>0)
			return configuration.collections.maxItems;
		return 25;
	}

	public int getCollectionsMaxNameLength(){
		if(configuration!=null && configuration.collections!=null && configuration.collections.maxNameLength>0)
			return configuration.collections.maxNameLength;
		return 40;
	}

	public int getCollectionsMaxDescriptionLength(){
		if(configuration!=null && configuration.collections!=null && configuration.collections.maxDescriptionLength>0)
			return configuration.collections.maxDescriptionLength;
		return 100;
	}

	@Parcel
	public static class Rule{
		public String id;
		public String text;
		public String hint;
		public Map<String, Translation> translations;

		public transient CharSequence parsedText;
		public transient CharSequence parsedHint;
		public transient boolean hintExpanded;

		private Translation findTranslationForCurrentLocale(){
			if(translations==null || translations.isEmpty())
				return null;
			Locale locale=Locale.getDefault();
			Translation t=translations.get(locale.toLanguageTag());
			if(t!=null)
				return t;
			return translations.get(locale.getLanguage());
		}

		public String getTranslatedText(){
			Translation translation=findTranslationForCurrentLocale();
			return translation==null || translation.text==null ? text : translation.text;
		}

		public String getTranslatedHint(){
			Translation translation=findTranslationForCurrentLocale();
			return translation==null || translation.hint==null ? hint : translation.hint;
		}

		@Parcel
		public static class Translation{
			public String text;
			public String hint;
		}
	}

	@Parcel
	public static class Configuration{
		public StatusesConfiguration statuses;
		public MediaAttachmentsConfiguration mediaAttachments;
		public PollsConfiguration polls;
		public URLsConfiguration urls;
		public TimelineAccessConfiguration timelinesAccess;
		public VapidConfiguration vapid;
		public TranslationConfiguration translation;
		public CollectionsConfiguration collections;
	}

	@Parcel
	public static class StatusesConfiguration{
		public int maxCharacters;
		public int maxMediaAttachments;
		public int charactersReservedPerUrl;
	}

	@Parcel
	public static class MediaAttachmentsConfiguration{
		public List<String> supportedMimeTypes;
		public int imageSizeLimit;
		public int imageMatrixLimit;
		public int videoSizeLimit;
		public int videoFrameRateLimit;
		public int videoMatrixLimit;
	}

	@Parcel
	public static class PollsConfiguration{
		public int maxOptions;
		public int maxCharactersPerOption;
		public int minExpiration;
		public int maxExpiration;
	}

	@Parcel
	public static class URLsConfiguration{
		public String streaming;
		public String status;
		public String about;
		public String privacyPolicy;
		public String termsOfService;
	}

	@Parcel
	public static class TimelineAccessConfiguration{
		public TimelineAccessConfigurationItem liveFeeds;
		public TimelineAccessConfigurationItem hashtagFeeds;
		public TimelineAccessConfigurationItem trendingLinkFeeds;
	}

	@Parcel
	public static class TimelineAccessConfigurationItem{
		public TimelineAccessValue local;
		public TimelineAccessValue remote;
	}

	@Parcel
	public static class VapidConfiguration{
		public String publicKey;
	}

	@Parcel
	public static class TranslationConfiguration{
		public boolean enabled=true;
	}

	@Parcel
	public static class CollectionsConfiguration{
		public int maxItems;
		public int maxNameLength;
		public int maxDescriptionLength;
	}

	public enum TimelineAccessValue{
		@SerializedName("public")
		PUBLIC,
		@SerializedName("authenticated")
		AUTHENTICATED,
		@SerializedName("disabled")
		DISABLED
	}
}
