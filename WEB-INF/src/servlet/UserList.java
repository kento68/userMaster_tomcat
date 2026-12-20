package servlet;

import java.io.IOException;
import java.util.List;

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
 * ユーザーマスタ一覧用Servlet。
 *
 * 一覧表示、検索、削除、CSV出力を行う。
 * Tomcat9環境のため、Servlet APIはjavax.servlet系を使用する。
 */
@WebServlet("/UserList")
public class UserList extends HttpServlet {
	private static final long serialVersionUID = 1L;
	private static final int DEFAULT_PAGE = 1;
	private static final int DEFAULT_PAGE_SIZE = 25;
	private static final int[] PAGE_SIZE_OPTIONS = {25, 50, 100};

	/**
	 * ユーザー一覧表示、行単位削除、行単位CSV出力を処理する。
	 *
	 * GETのactionに応じて処理し、最後に検索条件・ページ番号・表示件数を維持してJSPへ渡す。
	 */
	@Override
	protected void doGet(HttpServletRequest request, HttpServletResponse response)
			throws ServletException, IOException {

		request.setCharacterEncoding("UTF-8");
		response.setCharacterEncoding("UTF-8");
		if (!isAdmin(request)) {
			redirectMain(request, response);
			return;
		}

		String action = request.getParameter("action");
		String id = request.getParameter("id");
		String searchKeyword = FormValueNormalizer.normalize(request.getParameter("searchKeyword"));
		int pageSize = parsePageSize(request.getParameter("pageSize"));
		int page = parsePositiveInt(request.getParameter("page"), DEFAULT_PAGE);
		UserDAO userDAO = createUserDAO();
		System.out.println("DEBUG : UserList doGet action = " + action);
		System.out.println("DEBUG : UserList doGet id = " + id);

		if ("download".equals(action)) {
			if (isPositiveInteger(id)) {
				if (userDAO.downloadOne(Integer.parseInt(id))) {
					request.setAttribute("msg", "1件CSV出力しました。");
				} else {
					request.setAttribute("err", "CSV出力に失敗しました。対象データまたは出力先を確認してください。");
				}
			} else {
				request.setAttribute("err", "CSV出力対象のIDが不正です。");
			}
		} else if ("delete".equals(action)) {
			if (isPositiveInteger(id)) {
				if (userDAO.deleteOne(Integer.parseInt(id))) {
					request.setAttribute("msg", "1件削除しました。");
				} else {
					request.setAttribute("err", "削除に失敗しました。対象データを確認してください。");
				}
			} else {
				request.setAttribute("err", "削除対象のIDが不正です。");
			}
		}

		showList(request, response, userDAO, searchKeyword, page, pageSize);
	}

	/**
	 * ユーザー一覧のボタン操作を処理する。
	 *
	 * action parameterで新規登録画面遷移、選択削除、選択CSV出力、検索を切り替える。
	 */
	@Override
	protected void doPost(HttpServletRequest request, HttpServletResponse response)
			throws ServletException, IOException {

		request.setCharacterEncoding("UTF-8");
		response.setCharacterEncoding("UTF-8");
		if (!isAdmin(request)) {
			redirectMain(request, response);
			return;
		}

		String action = request.getParameter("action");
		String[] selectedIds = request.getParameterValues("selectedIds");
		String searchKeyword = FormValueNormalizer.normalize(request.getParameter("searchKeyword"));
		int pageSize = parsePageSize(request.getParameter("pageSize"));
		int page = parsePositiveInt(request.getParameter("page"), DEFAULT_PAGE);
		UserDAO userDAO = createUserDAO();
		System.out.println("DEBUG : UserList doPost action = " + action);

		try {
			if ("deleteSelected".equals(action)) {
				int deletedCount = deleteSelectedUsers(userDAO, selectedIds);
				if (deletedCount > 0) {
					request.setAttribute("msg", deletedCount + "件削除しました。");
				} else {
					request.setAttribute("err", "削除対象が選択されていないか、削除に失敗しました。");
				}
				showList(request, response, userDAO, searchKeyword, page, pageSize);
				return;
			}

			if ("downloadSelected".equals(action)) {
				int selectedCount = getValidSelectedCount(selectedIds);
				if (selectedCount > 0 && userDAO.downloadSelected(selectedIds)) {
					request.setAttribute("msg", selectedCount + "件CSV出力しました。");
				} else {
					request.setAttribute("err", "CSV出力に失敗しました。選択項目または出力先を確認してください。");
				}
				showList(request, response, userDAO, searchKeyword, page, pageSize);
				return;
			}

			if ("searchKeyword".equals(action)) {
				// 検索ボタン押下時は、現在選択されている表示件数を維持したまま1ページ目から表示する。
				showList(request, response, userDAO, searchKeyword, DEFAULT_PAGE, pageSize);
				return;
			}

			showList(request, response, userDAO, searchKeyword, page, pageSize);
		} catch (Exception e) {
			e.printStackTrace();
			request.setAttribute("err", "処理中にエラーが発生しました。");
			showList(request, response, userDAO, searchKeyword, page, pageSize);
		}
	}

	/**
	 * ユーザー一覧JSPへforwardする。
	 */
	private void showList(HttpServletRequest request, HttpServletResponse response, UserDAO userDAO,
			String searchKeyword, int requestedPage, int pageSize)
			throws ServletException, IOException {

		// ------------------------------------------------------------
		// 処理概要：一覧表示に必要なページング情報を計算する
		// 目的　　：初期25件表示、検索中のページ移動、表示件数変更を同じ処理で扱う
		// 処理内容：総件数、総ページ数、現在ページ、OFFSETを算出し、該当ページだけDBから取得する
		// ------------------------------------------------------------
		int totalCount = searchKeyword.isEmpty() ? userDAO.countAll() : userDAO.countSearch(searchKeyword);
		int totalPages = calculateTotalPages(totalCount, pageSize);
		int currentPage = clampPage(requestedPage, totalPages);
		int offset = (currentPage - 1) * pageSize;
		List<UserInfo> userlist = searchKeyword.isEmpty()
				? userDAO.findPage(offset, pageSize)
				: userDAO.searchPage(searchKeyword, offset, pageSize);

		request.setAttribute("userlist", userlist);
		request.setAttribute("searchKeyword", searchKeyword);
		request.setAttribute("pageSize", pageSize);
		request.setAttribute("currentPage", currentPage);
		request.setAttribute("totalPages", totalPages);
		request.setAttribute("totalCount", totalCount);

		RequestDispatcher rd = request.getRequestDispatcher("/WEB-INF/view/userlist.jsp");
		rd.forward(request, response);
	}

	/**
	 * 選択ユーザーを削除する。
	 *
	 * selectedIdsがnullの場合は未選択として扱い、処理しない。
	 */
	private int deleteSelectedUsers(UserDAO userDAO, String[] selectedIds) {
		int deletedCount = 0;

		if (selectedIds == null) {
			return deletedCount;
		}

		for (String idStr : selectedIds) {
			if (isPositiveInteger(idStr) && userDAO.deleteOne(Integer.parseInt(idStr))) {
				deletedCount++;
			}
		}

		return deletedCount;
	}

	/**
	 * 正常な選択ID件数を取得する。
	 *
	 * 不正なID文字列は処理対象外とし、画面改ざん時に成功件数へ含めない。
	 */
	private int getValidSelectedCount(String[] selectedIds) {
		int count = 0;

		if (selectedIds == null) {
			return count;
		}

		for (String idStr : selectedIds) {
			if (isPositiveInteger(idStr)) {
				count++;
			}
		}

		return count;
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
	 * 画面から送信された表示件数を取得する。
	 *
	 * 25、50、100以外の値は初期値25件に戻し、改ざん値による想定外の大量表示を防止する。
	 */
	private int parsePageSize(String value) {
		int pageSize = parsePositiveInt(value, DEFAULT_PAGE_SIZE);

		for (int allowedSize : PAGE_SIZE_OPTIONS) {
			if (pageSize == allowedSize) {
				return pageSize;
			}
		}

		return DEFAULT_PAGE_SIZE;
	}

	/**
	 * 正の整数parameterを取得する。
	 *
	 * @param value        request parameter
	 * @param defaultValue 不正値または未指定時の初期値
	 * @return 正の整数
	 */
	private int parsePositiveInt(String value, int defaultValue) {
		if (value == null || value.trim().isEmpty()) {
			return defaultValue;
		}

		try {
			int parsedValue = Integer.parseInt(value.trim());
			return parsedValue > 0 ? parsedValue : defaultValue;
		} catch (NumberFormatException e) {
			return defaultValue;
		}
	}

	/**
	 * 総件数と表示件数から総ページ数を計算する。
	 *
	 * 検索結果0件でも画面表示用に1ページ扱いとし、「1 / 1ページ（全0件）」と表示できるようにする。
	 */
	private int calculateTotalPages(int totalCount, int pageSize) {
		if (totalCount <= 0) {
			return 1;
		}

		return (int) Math.ceil((double) totalCount / pageSize);
	}

	/**
	 * 現在ページを有効範囲へ補正する。
	 *
	 * 削除後に最終ページの件数が減った場合でも、存在しないページへ移動しないようにする。
	 */
	private int clampPage(int page, int totalPages) {
		if (page < DEFAULT_PAGE) {
			return DEFAULT_PAGE;
		}

		return Math.min(page, totalPages);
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
	 * 管理者に紐づくログインユーザーか確認する。
	 * 承認者・作業者はユーザー管理画面の表示および操作を許可しない。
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
