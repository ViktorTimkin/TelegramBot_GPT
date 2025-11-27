import okhttp3.Call;
import okhttp3.OkHttpClient;
import okhttp3.Response;
import okhttp3.ResponseBody;
import org.example.bot.web.search.GoogleWebSearch;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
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
        googleWebSearch = new GoogleWebSearch("fakeKey", "fakeCx", okHttpClient);
    }
}
