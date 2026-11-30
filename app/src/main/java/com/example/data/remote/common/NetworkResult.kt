package com.example.data.remote.common

import android.content.Context
import androidx.annotation.StringRes
import com.example.R
import com.squareup.moshi.JsonDataException
import com.squareup.moshi.JsonEncodingException
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import kotlinx.coroutines.CancellationException
import retrofit2.HttpException

sealed interface NetworkResult<out T> {
  data class Success<T>(val data: T, val fromCache: Boolean = false) : NetworkResult<T>

  data class Error(val failure: NetworkFailure) : NetworkResult<Nothing>
}

sealed class NetworkFailure(
  val persianMessage: String,
  @StringRes val messageRes: Int,
  val cause: Throwable? = null,
) {
  open fun localizedMessage(context: Context): String = context.getString(messageRes)

  class NoInternet(cause: Throwable? = null) :
    NetworkFailure(
      "اتصال اینترنت برقرار نیست. لطفاً شبکه خود را بررسی کنید.",
      R.string.err_no_internet,
      cause,
    )

  class Timeout(cause: Throwable? = null) :
    NetworkFailure(
      "زمان پاسخ‌گویی سرور به پایان رسید. دوباره تلاش کنید.",
      R.string.err_timeout,
      cause,
    )

  class RateLimited(val retryAfterSeconds: Int? = null, cause: Throwable? = null) :
    NetworkFailure(
      if (retryAfterSeconds != null) {
        "تعداد درخواست‌ها بیش از حد مجاز است. لطفاً $retryAfterSeconds ثانیه صبر کنید."
      } else {
        "تعداد درخواست‌ها بیش از حد مجاز است. کمی بعد دوباره تلاش کنید."
      },
      if (retryAfterSeconds != null) R.string.err_rate_limited_seconds
      else R.string.err_rate_limited,
      cause,
    ) {
    override fun localizedMessage(context: Context): String =
      if (retryAfterSeconds != null) context.getString(messageRes, retryAfterSeconds)
      else context.getString(messageRes)
  }

  class NotFound(cause: Throwable? = null) :
    NetworkFailure("محتوای مورد نظر یافت نشد.", R.string.err_not_found, cause)

  class HttpError(val code: Int, val serverMessage: String? = null, cause: Throwable? = null) :
    NetworkFailure("خطا در ارتباط با سرور (کد $code).", R.string.err_http, cause) {
    override fun localizedMessage(context: Context): String = context.getString(messageRes, code)
  }

  class ParsingError(cause: Throwable? = null) :
    NetworkFailure("خطا در پردازش اطلاعات دریافتی از سرور.", R.string.err_parsing, cause)

  class GraphQLError(val details: String) :
    NetworkFailure("خطای سرویس اطلاعات انیمه: $details", R.string.err_graphql) {
    override fun localizedMessage(context: Context): String = context.getString(messageRes, details)
  }

  class SourceUnavailable(val details: String? = null) :
    NetworkFailure(details ?: "منبع پخش در دسترس نیست.", R.string.err_source_unavailable) {
    override fun localizedMessage(context: Context): String =
      details?.takeIf { it.isNotBlank() } ?: context.getString(messageRes)
  }

  class Unknown(cause: Throwable? = null) :
    NetworkFailure("خطای غیرمنتظره رخ داد. لطفاً دوباره تلاش کنید.", R.string.err_unknown, cause)
}

inline fun <T, R> NetworkResult<T>.map(transform: (T) -> R): NetworkResult<R> =
  when (this) {
    is NetworkResult.Success -> NetworkResult.Success(transform(data), fromCache)
    is NetworkResult.Error -> this
  }

suspend fun <T> safeNetworkCall(block: suspend () -> T): NetworkResult<T> {
  return try {
    NetworkResult.Success(block())
  } catch (e: CancellationException) {
    throw e
  } catch (e: UnknownHostException) {
    NetworkResult.Error(NetworkFailure.NoInternet(e))
  } catch (e: SocketTimeoutException) {
    NetworkResult.Error(NetworkFailure.Timeout(e))
  } catch (e: HttpException) {
    val failure =
      when (val code = e.code()) {
        404 -> NetworkFailure.NotFound(e)
        429 -> {
          val retryAfter = e.response()?.headers()?.get("Retry-After")?.toIntOrNull()
          NetworkFailure.RateLimited(retryAfter, e)
        }
        else -> NetworkFailure.HttpError(code, e.message(), e)
      }
    NetworkResult.Error(failure)
  } catch (e: JsonDataException) {
    NetworkResult.Error(NetworkFailure.ParsingError(e))
  } catch (e: JsonEncodingException) {
    NetworkResult.Error(NetworkFailure.ParsingError(e))
  } catch (e: IOException) {
    NetworkResult.Error(NetworkFailure.NoInternet(e))
  } catch (e: Exception) {
    NetworkResult.Error(NetworkFailure.Unknown(e))
  }
}
