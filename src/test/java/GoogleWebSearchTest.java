import okhttp3.Call;
import okhttp3.OkHttpClient;
import okhttp3.Response;
import okhttp3.ResponseBody;
import org.example.bot.web.search.GoogleWebSearch;
import org.junit.jupiter.api.BeforeEach;
import org.mockito.Mock;

public class GoogleWebSearchTest {
    @Mock
    OkHttpClient okHttpClient;
    @Mock
    Call call;
    @Mock
    Response response;
    @Mock
    ResponseBody body;

    GoogleWebSearch googleWebSearch;

    @BeforeEach
    void setup(){

    }
}
