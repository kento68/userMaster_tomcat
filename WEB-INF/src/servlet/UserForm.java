package servlet;

import java.io.IOException;

import javax.servlet.RequestDispatcher;
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;

import dao.UserDAO;
import model.User;
import model.UserInfo;
import util.FormValueNormalizer;

/**
 * ユーザーマスタ入力用Servlet。
 *
 * ユーザーの新規登録・更新を行う。
 * 登録前に入力値の正規化、必須チェック、桁数チェック、重複チェックを行う。
 */
@WebServlet("/UserForm")
public class UserForm extends HttpServlet {
	private static final long serialVersionUID = 1L;

	private static final int DEFAULT_LIST_PAGE = 1;
	private static final int DEFAULT_LIST_PAGE_SIZE = 25;
	private static final int NAME_MAX_LENGTH = 30;
	private static final int USERID_MAX_LENGTH = 10;
	private static final int PIN_MAX_LENGTH = 4;

	private static final String NAME_PATTERN = "^[\\p{IsHan}\\p{IsHiragana}\\p{IsKatakana}\\uFF66-\\uFF9FーｰA-Za-z ]+$";
	private static final String USERID_PATTERN = "^[A-Za-z0-9]+$";
	private static final String PIN_PATTERN = "^[0-9]+$";

	/**
	 * 新規登録画面または更新画面を表示する。
	 *
	 * action=updateかつidが正の整数の場合は、対象ユーザーをDBから取得してJSPへ渡す。
	 */
	@Override
	protected void doGet(HttpServletRequest request, HttpServletResponse response)
			throws ServletException, IOException {

		request.setCharacterEncoding("UTF-8");
		response.setCharacterEncoding("UTF-8");

		// 管理者以外はユーザーマスタ登録・更新画面へ入れない
		if (!isAdmin(request)) {
			redirectMain(request, response);
			return;
		}

		String action = request.getParameter("action");
		String id = request.getParameter("id");
		UserDAO userDAO = createUserDAO();

		System.out.println("DEBUG : UserForm doGet action = " + action);
		System.out.println("DEBUG : UserForm doGet id = " + id);

		// 更新時は対象ユーザー情報を取得して入力画面へ渡す
		if ("update".equals(action) && isPositiveInteger(id)) {
			UserInfo userinfo = userDAO.findOne(Integer.parseInt(id));
			request.setAttribute("userinfo", userinfo);
			request.setAttribute("msg", "項目を編集してください。");
		}

		forwardForm(request, response);
	}

	/**
	 * ユーザー登録・更新を行う。
	 *
	 * JSPから送信されたparameterを正規化し、DB登録前に入力チェックを完了させる。
	 */
	@Override
	protected void doPost(HttpServletRequest request, HttpServletResponse response)
			throws ServletException, IOException {

		request.setCharacterEncoding("UTF-8");
		response.setCharacterEncoding("UTF-8");

		// 管理者以外は登録・更新処理を許可しない
		if (!isAdmin(request)) {
			redirectMain(request, response);
			return;
		}

		String id = request.getParameter("id");
		int userId = isPositiveInteger(id) ? Integer.parseInt(id) : 0;
		UserDAO userDAO = createUserDAO();

		// idが正の整数なら更新、未指定なら新規登録として扱う
		// JSPのhidden id改ざんや空文字送信でNumberFormatExceptionが出ないよう、isPositiveIntegerで事前確認する
		System.out.println("DEBUG : UserForm doPost id = " + id);

		// ------------------------------------------------------------
		// 処理概要：form入力値をDB登録前に正規化する
		// 目的　　：表記ゆれ、登録エラー、画面表示不具合を防止する
		// 処理内容：前後スペース除去、半角変換、不正文字チェックを行う
		// ------------------------------------------------------------
		String userid = FormValueNormalizer.normalize(request.getParameter("userid"));
		String department = FormValueNormalizer.normalize(request.getParameter("department"));
		String name = normalizeName(request.getParameter("name"));
		String pin = FormValueNormalizer.normalize(request.getParameter("pin"));
		String authority = FormValueNormalizer.normalize(request.getParameter("authority"));
		String condition = FormValueNormalizer.normalize(request.getParameter("condition"));

		/*
		 * ﾕｰｻﾞIDについて：
		 * ・新規登録時はSQL側で自動採番するため、未入力で問題ない
		 * ・更新時はDBに登録済みのﾕｰｻﾞIDを保持して処理する
		 *
		 * 注意：
		 * UserDAO.insertOne() 側で既存useridの最大値から次のUxxxを採番する。
		 * 画面側から新規登録用useridを受け取らないことで、手入力による重複や表記ゆれを防止する。
		 */
		// 入力エラー時に画面へ戻すため、正規化済みの入力値をModelへ詰めてrequest属性へ渡せるようにする
		UserInfo inputUserinfo = userId > 0
				? new UserInfo(userId, userid, department, name, pin, authority, condition)
				: new UserInfo(userid, department, name, pin, authority, condition);

		/*
		 * 必須項目チェック。
		 *
		 * ﾕｰｻﾞIDはSQL側で自動採番するため、新規登録時は必須チェック対象外。
		 * 部署、名前、PIN、権限、状態のみ必須として確認する。
		 */
		if (hasBlank(department, name, pin, authority, condition)) {
			System.out.println("DEBUG : UserForm validation = required blank");
			forwardFormWithError(request, response, inputUserinfo, "未記入の項目があります。必須項目を確認してください。");
			return;
		}

		/*
		 * ﾕｰｻﾞIDの形式チェック。
		 *
		 * 新規登録時：
		 * ・SQL側で自動採番するためチェックしない
		 *
		 * 更新時：
		 * ・既存ﾕｰｻﾞIDが送信されるため、半角英数字10文字以内か確認する
		 */
		if (userId > 0 && !isValidUserid(userid)) {
			System.out.println("DEBUG : UserForm validation = userid format error");
			forwardFormWithError(request, response, inputUserinfo, "ユーザーIDは半角英数字10文字以内で入力してください。");
			return;
		}

		/*
		 * ﾕｰｻﾞIDの重複チェック。
		 *
		 * 新規登録時：
		 * ・SQL側で自動採番するためチェックしない
		 *
		 * 更新時：
		 * ・自分自身のidを除外して、同じﾕｰｻﾞIDの重複登録を防止する
		 */
		if (userId > 0 && userDAO.existsUserid(userid, userId)) {
			System.out.println("DEBUG : UserForm validation = userid duplicate");
			forwardFormWithError(request, response, inputUserinfo, "同じユーザーIDが既に登録されています。");
			return;
		}

		// 名前項目は日本語を許可するが、文字間の空白は半角スペースに統一する
		if (!isValidName(name)) {
			System.out.println("DEBUG : UserForm validation = name format error");
			forwardFormWithError(request, response, inputUserinfo,
					"名前は必須です。日本語、半角英字、半角スペースで30文字以内にしてください。");
			return;
		}

		// 更新時は自分自身のidを除外して、同じ名前の重複登録を防止する
		if (userDAO.existsName(name, userId)) {
			System.out.println("DEBUG : UserForm validation = name duplicate");
			forwardFormWithError(request, response, inputUserinfo, "同じ名前が既に登録されています。");
			return;
		}

		// PINはログイン判定に使用するため、半角数字のみ許可する
		if (!isValidPin(pin)) {
			System.out.println("DEBUG : UserForm validation = pin format error");
			forwardFormWithError(request, response, inputUserinfo, "PINは半角数字4桁以内で入力してください。");
			return;
		}

		if (userId > 0) {
			System.out.println("DEBUG : UserForm save mode = update");
			// 更新時は既存idをキーに1件だけ更新する。失敗時は入力値を保持したままフォームへ戻す。
			if (!userDAO.updateOne(inputUserinfo)) {
				System.out.println("DEBUG : UserForm update result = failed");
				forwardFormWithError(request, response, inputUserinfo, "更新に失敗しました。入力内容を確認してください。");
				return;
			}
			request.setAttribute("msg", "1件更新しました。");
		} else {
			System.out.println("DEBUG : UserForm save mode = insert");
			// 新規登録時のuseridはDAO側でUxxx採番する。登録に失敗した場合は一覧へ進まずフォームへ戻す。
			if (!userDAO.insertOne(inputUserinfo)) {
				System.out.println("DEBUG : UserForm insert result = failed");
				forwardFormWithError(request, response, inputUserinfo, "登録に失敗しました。入力内容とユーザーID採番状況を確認してください。");
				return;
			}
			request.setAttribute("msg", "1件登録しました。");
		}

		// 登録・更新後は一覧画面へ戻すが、一覧の初期仕様に合わせて1ページ目25件だけを表示する。
		forwardDefaultList(request, response, userDAO);
		return;
	}

	/**
	 * 登録・更新後の一覧表示を初期ページング状態で準備する。
	 *
	 * UserList Servletを経由しない既存forward仕様を維持しつつ、
	 * userlist.jsp側で必要なページング属性を不足なく設定する。
	 */
	private void forwardDefaultList(HttpServletRequest request, HttpServletResponse response, UserDAO userDAO)
			throws ServletException, IOException {

		int totalCount = userDAO.countAll();
		int totalPages = totalCount <= 0 ? 1 : (int) Math.ceil((double) totalCount / DEFAULT_LIST_PAGE_SIZE);

		request.setAttribute("userlist", userDAO.findPage(0, DEFAULT_LIST_PAGE_SIZE));
		request.setAttribute("searchKeyword", "");
		request.setAttribute("pageSize", DEFAULT_LIST_PAGE_SIZE);
		request.setAttribute("currentPage", DEFAULT_LIST_PAGE);
		request.setAttribute("totalPages", totalPages);
		request.setAttribute("totalCount", totalCount);

		RequestDispatcher rd = request.getRequestDispatcher("/WEB-INF/view/userlist.jsp");
		rd.forward(request, response);
	}

	/**
	 * 名前項目を正規化する。
	 *
	 * @param value JSPから送信された名前
	 * @return 前後スペースを除去し、連続空白を半角スペース1つに統一した名前
	 */
	private String normalizeName(String value) {
		return FormValueNormalizer.normalize(value).replaceAll("\\s+", " ");
	}

	/**
	 * ユーザーIDの形式を確認する。
	 *
	 * 更新時のみ使用する。
	 * 新規登録時はSQL側で自動採番するため、このチェックは行わない。
	 */
	private boolean isValidUserid(String userid) {
		return userid != null
				&& !userid.isEmpty()
				&& userid.length() <= USERID_MAX_LENGTH
				&& userid.matches(USERID_PATTERN);
	}

	/**
	 * 名前の形式を確認する。
	 */
	private boolean isValidName(String name) {
		return name != null
				&& !name.isEmpty()
				&& name.length() <= NAME_MAX_LENGTH
				&& name.matches(NAME_PATTERN);
	}

	/**
	 * PINの形式を確認する。
	 */
	private boolean isValidPin(String pin) {
		return pin != null
				&& !pin.isEmpty()
				&& pin.length() <= PIN_MAX_LENGTH
				&& pin.matches(PIN_PATTERN);
	}

	/**
	 * 必須項目に空欄が含まれているか確認する。
	 */
	private boolean hasBlank(String... values) {
		for (String value : values) {
			if (value == null || value.isEmpty()) {
				return true;
			}
		}
		return false;
	}

	/**
	 * 入力画面へforwardする。
	 */
	private void forwardForm(HttpServletRequest request, HttpServletResponse response)
			throws ServletException, IOException {

		RequestDispatcher rd = request.getRequestDispatcher("/WEB-INF/view/userform.jsp");
		rd.forward(request, response);
	}

	/**
	 * 入力エラー時に入力値を保持して入力画面へ戻す。
	 */
	private void forwardFormWithError(HttpServletRequest request, HttpServletResponse response, UserInfo userinfo,
			String errorMessage) throws ServletException, IOException {

		request.setAttribute("userinfo", userinfo);
		request.setAttribute("err", errorMessage);
		forwardForm(request, response);
	}

	/**
	 * ID文字列が正の整数か確認する。
	 */
	private boolean isPositiveInteger(String value) {
		if (value == null || value.trim().isEmpty()) {
			return false;
		}

		try {
			return Integer.parseInt(value.trim()) > 0;
		} catch (NumberFormatException e) {
			return false;
		}
	}

	/**
	 * DAOをリクエスト処理ごとに生成する。
	 *
	 * Servletは複数リクエストでインスタンス共有されるため、DB接続状態を持つDAOをフィールド共有しない。
	 */
	private UserDAO createUserDAO() {
		return new UserDAO();
	}

	/**
	 * 管理者に紐づくログインユーザーか確認する。
	 * 承認者・作業者はユーザー登録・更新処理を許可しない。
	 */
	private boolean isAdmin(HttpServletRequest request) {
		HttpSession session = request.getSession(false);
		User loginUser = session == null ? null : (User) session.getAttribute("loginUser");
		return loginUser != null && loginUser.isAdmin();
	}

	/**
	 * 管理者以外が直接URL指定した場合は、ログイン画面へ戻す。
	 *
	 * userMaster単体プロジェクトには /main Servlet が存在しないため、
	 * 存在しないURLへ遷移して404にならないよう /Login へ戻す。
	 */
	private void redirectMain(HttpServletRequest request, HttpServletResponse response) throws IOException {
		response.sendRedirect(request.getContextPath() + "/Login");
	}
}
