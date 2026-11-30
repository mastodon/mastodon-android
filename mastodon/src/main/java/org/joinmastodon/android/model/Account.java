package org.joinmastodon.android.model;

import android.text.TextUtils;

import com.google.gson.annotations.SerializedName;

import org.joinmastodon.android.GlobalUserPreferences;
import org.joinmastodon.android.api.ObjectValidationException;
import org.joinmastodon.android.api.RequiredField;
import org.parceler.Parcel;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * Represents a user of Mastodon and their associated profile.
 */
@Parcel
public non-sealed class Account extends BaseModel implements AccountOrPartial{
	// Base attributes

	/**
	 * The account id
	 */
	@RequiredField
	public String id;
	/**
	 * The username of the account, not including domain.
	 */
	@RequiredField
	public String username;
	/**
	 * The Webfinger account URI. Equal to username for local users, or username@domain for remote users.
	 */
	@RequiredField
	public String acct;
	/**
	 * The location of the user's profile page.
	 */
	@RequiredField
	public String url;

	// Display attributes

	/**
	 * The profile's display name.
	 */
	@RequiredField
	public String displayName;
	/**
	 * The profile's bio / description.
	 */
	@RequiredField
	public String note;
	/**
	 * An image icon that is shown next to statuses and in the profile.
	 */
	@RequiredField
	public String avatar;
	/**
	 * A static version of the avatar. Equal to avatar if its value is a static image; different if avatar is an animated GIF.
	 */
	public String avatarStatic;
	/**
	 * An image banner that is shown above the profile and in profile cards.
	 */
	@RequiredField
	public String header;
	/**
	 * A static version of the header. Equal to header if its value is a static image; different if header is an animated GIF.
	 */
	public String headerStatic;
	/**
	 * Whether the account manually approves follow requests.
	 */
	public boolean locked;
	/**
	 * Custom emoji entities to be used when rendering the profile. If none, an empty array will be returned.
	 */
	public List<Emoji> emojis;
	/**
	 * Whether the account has opted into discovery features such as the profile directory.
	 */
	public boolean discoverable;

	// Statistical attributes

	/**
	 * When the account was created.
	 */
	@RequiredField
	public Instant createdAt;
	/**
	 * When the most recent status was posted.
	 */
//	@RequiredField
	public LocalDate lastStatusAt;
	/**
	 * How many statuses are attached to this account.
	 */
	public long statusesCount;
	/**
	 * The reported followers of this profile.
	 */
	public long followersCount;
	/**
	 * The reported follows of this profile.
	 */
	public long followingCount;

	// Optional attributes

	/**
	 * Indicates that the profile is currently inactive and that its user has moved to a new account.
	 */
	public Account moved;
	/**
	 * Additional metadata attached to a profile as name-value pairs.
	 */
	public List<AccountField> fields;
	/**
	 * A presentational flag. Indicates that the account may perform automated actions, may not be monitored, or identifies as a robot.
	 */
	public boolean bot;
	/**
	 * An extra entity to be used with API methods to verify credentials and update credentials.
	 */
	public Source source;
	/**
	 * An extra entity returned when an account is suspended.
	 */
	public boolean suspended;
	/**
	 * When a timed mute will expire, if applicable.
	 */
	public Instant muteExpiresAt;
	public boolean noindex;
	public List<PublicRole> roles;
	public Role role;
	public boolean showMedia=true;
	public boolean showMediaReplies=false;
	public boolean showFeatured=true;
	public FeatureApproval featureApproval;

	public State state;


	@Override
	public void postprocess() throws ObjectValidationException{
		super.postprocess();
		if(fields!=null){
			for(AccountField f:fields){
				if(f==null)
					throw new ObjectValidationException("fields array contains null");
				f.postprocess();
			}
		}
		if(emojis!=null){
			for(Emoji e:emojis){
				if(e==null)
					throw new ObjectValidationException("emojis array contains null");
				e.postprocess();
			}
		}
		if(moved!=null)
			moved.postprocess();
		if(TextUtils.isEmpty(displayName))
			displayName=username;
		if(roles!=null){
			for(PublicRole r:roles){
				if(r==null)
					throw new ObjectValidationException("roles array contains null");
				r.postprocess();
			}
		}
		if(role!=null){
			try{
				role.postprocess();
			}catch(ObjectValidationException x){
				role=null;
			}
		}
	}

	public boolean isLocal(){
		return !acct.contains("@");
	}

	public String getDomain(){
		String[] parts=acct.split("@", 2);
		return parts.length==1 ? null : parts[1];
	}

	public String getDisplayUsername(){
		return '@'+acct;
	}

	public static Account makeFallback(String id){
		Account a=new Account();
		a.id=id;
		a.username="_"+id;
		a.acct=a.username;
		a.url="https://example.com";
		a.displayName="UNKNOWN";
		a.note="";
		a.avatar="";
		a.header="";
		a.createdAt=Instant.now();
		return a;
	}

	@Override
	public String toString(){
		return "Account{"+
				"id='"+id+'\''+
				", username='"+username+'\''+
				", acct='"+acct+'\''+
				", url='"+url+'\''+
				", displayName='"+displayName+'\''+
				", note='"+note+'\''+
				", avatar='"+avatar+'\''+
				", avatarStatic='"+avatarStatic+'\''+
				", header='"+header+'\''+
				", headerStatic='"+headerStatic+'\''+
				", locked="+locked+
				", emojis="+emojis+
				", discoverable="+discoverable+
				", createdAt="+createdAt+
				", lastStatusAt="+lastStatusAt+
				", statusesCount="+statusesCount+
				", followersCount="+followersCount+
				", followingCount="+followingCount+
				", moved="+moved+
				", fields="+fields+
				", bot="+bot+
				", source="+source+
				", suspended="+suspended+
				", muteExpiresAt="+muteExpiresAt+
				", noindex="+noindex+
				'}';
	}

	public void update(Profile profile){
		showMedia=profile.showMedia;
		showMediaReplies=profile.showMediaReplies;
		showFeatured=profile.showFeatured;
	}

	@Override
	public String getID(){
		return id;
	}

	@Override
	public String getAvatar(){
		return GlobalUserPreferences.playGifs ? avatar : avatarStatic;
	}

	@Override
	public String getURL(){
		return url;
	}

	@Override
	public String getUsername(){
		return acct;
	}

	@Parcel
	public static class PublicRole extends BaseModel{
		@RequiredField
		public String id;
		@RequiredField
		public String name;
		public String color;
	}

	@Parcel
	public static class State{
		public boolean functional;
		public boolean confirmed;
		public boolean approved;
		public String error;
		public String errorCode;
	}

	@Parcel
	public static class FeatureApproval{
		public List<String> manual;
		public List<String> automatic;
		public FeaturePolicy currentUser=FeaturePolicy.UNKNOWN;

		public boolean isAllowed(){
			return currentUser!=null && currentUser.isAllowed();
		}

		public boolean canBeAddedByFollowers(){
			return (manual!=null && manual.contains("followers")) || (automatic!=null && automatic.contains("followers"));
		}
	}

	public enum FeaturePolicy{
		@SerializedName("automatic")
		AUTOMATIC,
		@SerializedName("manual")
		MANUAL,
		@SerializedName("denied")
		DENIED,
		@SerializedName("unknown")
		UNKNOWN,
		@SerializedName("missing")
		MISSING;

		public boolean isAllowed(){
			return this==AUTOMATIC || this==MANUAL;
		}
	}
}
