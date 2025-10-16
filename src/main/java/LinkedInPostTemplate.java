import com.rometools.rome.feed.synd.SyndEntry;
import com.rometools.rome.feed.synd.SyndCategory;
import java.util.List;

public class LinkedInPostTemplate {

    public static String generatePost(SyndEntry entry) {
        String title = entry.getTitle();
        String link = entry.getLink();
        List<SyndCategory> categories = entry.getCategories();

        StringBuilder post = new StringBuilder();
        post.append("Hello connections,\n\n");
        post.append(title).append("\n\n");
        post.append("Key Topics:\n");

        // Add categories as bullet points (up to 5)
        int maxCategories = Math.min(categories.size(), 5);
        for (int i = 0; i < maxCategories; i++) {
            SyndCategory category = categories.get(i);
            post.append("✅ ").append(category.getName());
            if (i < maxCategories - 1) {
                post.append("\n");
            }
        }

        // If no categories, add a default message
        if (categories.isEmpty()) {
            post.append("✅ Technical insights and best practices");
        }

        post.append("\n\nArticle Link: ").append(link);
        post.append("\n\nHope this helps!\n\n");

        // Add hashtags from categories (up to 4)
        int maxHashtags = Math.min(categories.size(), 4);
        for (int i = 0; i < maxHashtags; i++) {
            SyndCategory category = categories.get(i);
            String hashtag = formatAsHashtag(category.getName());
            post.append(hashtag).append(" ");
        }

        // If no categories, add default hashtags
        if (categories.isEmpty()) {
            post.append("hashtag#Technology hashtag#Programming hashtag#Tech hashtag#Innovation");
        }

        return post.toString();
    }

    private static String formatAsHashtag(String categoryName) {
        if (categoryName == null || categoryName.trim().isEmpty()) {
            return "#Tech";
        }

        // Clean and format the category name
        String cleaned = categoryName.trim();
        // Capitalize first letter of each word (camelCase style for hashtags)
        String[] words = cleaned.split("-");
        StringBuilder hashtag = new StringBuilder("#");


        for (String word : words) {
            System.out.println("words: "+word);
            if (!word.isEmpty()) {
                hashtag.append(word.substring(0, 1).toUpperCase());
                if (word.length() > 1) {
                    hashtag.append(word.substring(1).toLowerCase());
                }
            }
        }

        return hashtag.toString();
    }

    // Alternative method for testing with string arrays
    public static String generatePost(String title, String link, String[] categoryNames) {
        StringBuilder post = new StringBuilder();
        post.append("Hello connections,\n\n");
        post.append(title).append("\n\n");
        post.append("Key Topics:\n");

        // Add categories as bullet points (up to 5)
        int maxCategories = Math.min(categoryNames.length, 5);
        for (int i = 0; i < maxCategories; i++) {
            post.append("✅ ").append(categoryNames[i]);
            if (i < maxCategories - 1) {
                post.append("\n");
            }
        }

        // If no categories, add a default message
        if (categoryNames.length == 0) {
            post.append("✅ Technical insights and best practices");
        }

        post.append("\n\nArticle Link: ").append(link);
        post.append("\n\nHope this helps!\n\n");

        // Add hashtags from categories (up to 4)
        int maxHashtags = Math.min(categoryNames.length, 4);
        for (int i = 0; i < maxHashtags; i++) {
            String hashtag = formatAsHashtag(categoryNames[i]);
            post.append(hashtag).append(" ");
        }

        // If no categories, add default hashtags
        if (categoryNames.length == 0) {
            post.append("hashtag#Technology hashtag#Programming hashtag#Tech hashtag#Innovation");
        }

        return post.toString();
    }
}