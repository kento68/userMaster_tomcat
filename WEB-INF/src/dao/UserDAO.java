package dao;

import java.io.IOException;
import java.io.PrintWriter;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

import javax.naming.Context;
import javax.naming.InitialContext;
import javax.naming.NamingException;
import javax.sql.DataSource;

import model.UserInfo;

/**
 * ユーザーマスタDAO。
 *
 * user_master.usersテーブルに対して一覧取得、検索、登録、更新、削除、CSV出力を行う。
 */
public class UserDAO {

	private Connection db;
	private PreparedStatement ps;
	private ResultSet rs;

	/**
	 * TomcatのJNDI DataSourceからDB接続を取得する。
	 */
	private void getConnection() throws NamingException, SQLException {
		Context context = new InitialContext();
		DataSource ds = (DataSource) context.lookup("java:comp/env/jdbc/jsp");
		this.db = ds.getConnection();
		// 接続プールから再利用された接続でも、ユーザーマスタの登録・更新・削除は自動コミットで実行する。
		this.db.setAutoCommit(true);
	}

	/**
	 * DBリソースを解放する。
	 */
	private void disconnect() {
		try {
			if (rs != null) {
				rs.close();
			}
			if (ps != null) {
				ps.close();
			}
			if (db != null) {
				db.close();
			}
		} catch (SQLException e) {
			e.printStackTrace();
		}
	}

	/**
	 * ユーザーマスタを全件取得する。
	 *
	 * @return ユーザー一覧
	 */
	public List<UserInfo> findAll() {
		List<UserInfo> userinfolist = new ArrayList<>();

		try {
			this.getConnection();

			// 一覧画面で見つけやすいよう、主要項目の昇順で並べる。
			ps = db.prepareStatement(
					"SELECT * FROM user_master.users "
							+ "ORDER BY userid ASC, department ASC, name ASC, pin ASC, authority ASC, `condition` ASC, id ASC");

			rs = ps.executeQuery();

			while (rs.next()) {
				userinfolist.add(toUserInfo(rs));
			}
		} catch (SQLException | NamingException e) {
			e.printStackTrace();
		} finally {
			this.disconnect();
		}

		return userinfolist;
	}

	/**
	 * ユーザーマスタの全件数を取得する。
	 *
	 * @return user_master.users の総件数
	 */
	public int countAll() {
		int count = 0;

		try {
			this.getConnection();

			// 一覧画面のページ数計算に使用するため、削除や検索後は毎回最新件数を取得する。
			ps = db.prepareStatement("SELECT COUNT(*) FROM user_master.users");
			rs = ps.executeQuery();

			if (rs.next()) {
				count = rs.getInt(1);
			}
		} catch (SQLException | NamingException e) {
			e.printStackTrace();
		} finally {
			this.disconnect();
		}

		return count;
	}

	/**
	 * ユーザーマスタをページ単位で取得する。
	 *
	 * @param offset 取得開始位置。0始まり
	 * @param limit  取得件数。画面の表示件数
	 * @return 指定ページ分のユーザー一覧
	 */
	public List<UserInfo> findPage(int offset, int limit) {
		List<UserInfo> userinfolist = new ArrayList<>();

		try {
			this.getConnection();

			// 初期表示やページ移動時に必要な件数だけ取得し、一覧表示の負荷を抑える。
			ps = db.prepareStatement(
					"SELECT * FROM user_master.users "
							+ "ORDER BY userid ASC, department ASC, name ASC, pin ASC, authority ASC, `condition` ASC, id ASC "
							+ "LIMIT ? OFFSET ?");
			ps.setInt(1, limit);
			ps.setInt(2, offset);

			rs = ps.executeQuery();

			while (rs.next()) {
				userinfolist.add(toUserInfo(rs));
			}
		} catch (SQLException | NamingException e) {
			e.printStackTrace();
		} finally {
			this.disconnect();
		}

		return userinfolist;
	}

	/**
	 * ログイン画面のプルダウン候補を取得する。
	 *
	 * 状態が「有効」のユーザーだけを表示し、無効ユーザーの誤ログイン選択を防止する。
	 *
	 * @return ログイン選択用ユーザー一覧
	 */
	public List<UserInfo> findLoginCandidates() {
		List<UserInfo> userinfolist = new ArrayList<>();

		try {
			this.getConnection();

			// ログイン画面では有効ユーザーのみを選択候補にする。
			ps = db.prepareStatement(
					"SELECT * FROM user_master.users "
							+ "WHERE `condition` = ? "
							+ "ORDER BY department ASC, authority ASC, name ASC, userid ASC, id ASC");
			ps.setString(1, "有効");

			rs = ps.executeQuery();
			while (rs.next()) {
				userinfolist.add(toUserInfo(rs));
			}
		} catch (SQLException | NamingException e) {
			e.printStackTrace();
		} finally {
			this.disconnect();
		}

		return userinfolist;
	}

	/**
	 * ID指定でユーザーを1件取得する。
	 *
	 * @param id ユーザーID
	 * @return 対象ユーザー。存在しない場合はnull
	 */
	public UserInfo findOne(int id) {
		UserInfo userinfo = null;

		try {
			this.getConnection();

			// 更新画面表示、1件CSV出力で使用するため主キーidで完全一致検索する。
			ps = db.prepareStatement("SELECT * FROM user_master.users WHERE id = ?");
			ps.setInt(1, id);
			rs = ps.executeQuery();

			if (rs.next()) {
				userinfo = toUserInfo(rs);
			}
		} catch (SQLException | NamingException e) {
			e.printStackTrace();
		} finally {
			this.disconnect();
		}

		return userinfo;
	}

	/**
	 * ユーザーマスタを登録する。
	 *
	 * @param userinfo 登録対象ユーザー
	 * @return 登録成功時true
	 */
	public boolean insertOne(UserInfo userinfo) {
		try {
			this.getConnection();

			// ------------------------------------------------------------
			// 処理概要：ユーザーマスタへ新規ユーザーを登録する
			// 目的　　：既存useridの最大値から次のUxxxを採番し、重複キー発生を防止する
			// 注意点　：DB側の自動採番が固定値を返す環境でも登録できるよう、DAO側で採番する
			// ------------------------------------------------------------
			// 新規作成画面ではユーザーIDを直接入力させないため、DB登録直前にDAO側で採番する
			String nextUserid = generateNextUserid();
			userinfo.setUserid(nextUserid);

			// 登録失敗時に採番値を確認できるよう、Tomcatログへ採番後のuseridを出力する
			System.out.println("DEBUG : UserDAO insertOne next userid = " + nextUserid);

			// 採番したuseridを含めてINSERTし、ログイン候補・一覧表示・CSV出力で同じIDを参照できるようにする
			ps = db.prepareStatement(
					"INSERT INTO user_master.users(userid, department, name, pin, authority, `condition`) "
							+ "VALUES(?, ?, ?, ?, ?, ?)");

			setUserParams(ps, userinfo);

			return ps.executeUpdate() == 1;
		} catch (SQLException | NamingException e) {
			System.out.println("DEBUG : UserDAO insertOne failed = " + e.getMessage());
			return false;
		} finally {
			this.disconnect();
		}
	}

	/**
	 * ユーザーマスタを更新する。
	 *
	 * @param userinfo 更新対象ユーザー
	 * @return 更新成功時true
	 */
	public boolean updateOne(UserInfo userinfo) {
		try {
			this.getConnection();

			// WHERE idで更新対象を限定し、他ユーザーを誤更新しないようにする。
			ps = db.prepareStatement(
					"UPDATE user_master.users SET userid=?, department=?, name=?, pin=?, authority=?, `condition`=? "
							+ "WHERE id=?");

			setUserParams(ps, userinfo);
			ps.setInt(7, userinfo.getId());

			return ps.executeUpdate() == 1;
		} catch (SQLException | NamingException e) {
			e.printStackTrace();
			return false;
		} finally {
			this.disconnect();
		}
	}

	/**
	 * ユーザーマスタを削除する。
	 *
	 * @param id 削除対象ID
	 * @return 削除成功時true
	 */
	public boolean deleteOne(int id) {
		try {
			this.getConnection();

			// 主キーidで削除対象を限定し、一覧画面の1行削除・選択削除で使用する。
			ps = db.prepareStatement("DELETE FROM user_master.users WHERE id=?");
			ps.setInt(1, id);

			return ps.executeUpdate() == 1;
		} catch (SQLException | NamingException e) {
			e.printStackTrace();
			return false;
		} finally {
			this.disconnect();
		}
	}

	/**
	 * ユーザーマスタを部分一致検索する。
	 *
	 * @param search 検索キーワード
	 * @return 検索結果一覧
	 */
	public List<UserInfo> searchOne(String search) {
		List<UserInfo> userinfolist = new ArrayList<>();

		try {
			this.getConnection();

			// LIKE条件でユーザーID、部署、名前、PIN、権限、状態を横断検索する。
			ps = db.prepareStatement(
					"SELECT * FROM user_master.users "
							+ "WHERE userid LIKE ? OR department LIKE ? OR name LIKE ? OR pin LIKE ? OR authority LIKE ? OR `condition` LIKE ? "
							+ "ORDER BY userid ASC, department ASC, name ASC, pin ASC, authority ASC, `condition` ASC, id ASC");

			String pattern = "%" + search + "%";
			for (int i = 1; i <= 6; i++) {
				ps.setString(i, pattern);
			}

			rs = ps.executeQuery();

			while (rs.next()) {
				userinfolist.add(toUserInfo(rs));
			}
		} catch (SQLException | NamingException e) {
			e.printStackTrace();
		} finally {
			this.disconnect();
		}

		return userinfolist;
	}

	/**
	 * 検索条件に一致するユーザー件数を取得する。
	 *
	 * @param search 検索キーワード
	 * @return LIKE検索に一致した件数
	 */
	public int countSearch(String search) {
		int count = 0;

		try {
			this.getConnection();

			// LIKE条件はsearchPageと同じ対象列にそろえ、ページ数と表示内容のズレを防止する。
			ps = db.prepareStatement(
					"SELECT COUNT(*) FROM user_master.users "
							+ "WHERE userid LIKE ? OR department LIKE ? OR name LIKE ? OR pin LIKE ? OR authority LIKE ? OR `condition` LIKE ?");

			setSearchPatternParams(ps, search);

			rs = ps.executeQuery();
			if (rs.next()) {
				count = rs.getInt(1);
			}
		} catch (SQLException | NamingException e) {
			e.printStackTrace();
		} finally {
			this.disconnect();
		}

		return count;
	}

	/**
	 * 検索条件に一致するユーザーをページ単位で取得する。
	 *
	 * @param search 検索キーワード
	 * @param offset 取得開始位置。0始まり
	 * @param limit  取得件数。画面の表示件数
	 * @return 検索結果のうち指定ページ分のユーザー一覧
	 */
	public List<UserInfo> searchPage(String search, int offset, int limit) {
		List<UserInfo> userinfolist = new ArrayList<>();

		try {
			this.getConnection();

			// 検索中も必要なページ分だけ取得し、検索結果が多い場合の画面表示負荷を抑える。
			ps = db.prepareStatement(
					"SELECT * FROM user_master.users "
							+ "WHERE userid LIKE ? OR department LIKE ? OR name LIKE ? OR pin LIKE ? OR authority LIKE ? OR `condition` LIKE ? "
							+ "ORDER BY userid ASC, department ASC, name ASC, pin ASC, authority ASC, `condition` ASC, id ASC "
							+ "LIMIT ? OFFSET ?");

			setSearchPatternParams(ps, search);
			ps.setInt(7, limit);
			ps.setInt(8, offset);

			rs = ps.executeQuery();

			while (rs.next()) {
				userinfolist.add(toUserInfo(rs));
			}
		} catch (SQLException | NamingException e) {
			e.printStackTrace();
		} finally {
			this.disconnect();
		}

		return userinfolist;
	}

	/**
	 * ユーザーID重複を確認する。
	 *
	 * @param userid ユーザーID
	 * @param excludeId 更新時に除外する自分自身のID
	 * @return 重複ありの場合true
	 */
	public boolean existsUserid(String userid, int excludeId) {
		return existsByColumn("userid", userid, excludeId);
	}

	/**
	 * 名前重複を確認する。
	 *
	 * @param name 名前
	 * @param excludeId 更新時に除外する自分自身のID
	 * @return 重複ありの場合true
	 */
	public boolean existsName(String name, int excludeId) {
		return existsByColumn("name", name, excludeId);
	}

	/**
	 * ログイン入力値に一致するユーザーを取得する。
	 *
	 * ユーザー名欄にはuseridまたはnameのどちらが入力されても認証できるようにする。
	 * PINは画面のパスワード欄から送信された値と完全一致で判定する。
	 *
	 * @param loginName ログイン画面のユーザー名入力値
	 * @param pin ログイン画面のパスワード入力値
	 * @return 認証対象ユーザー。存在しない場合はnull
	 */
	public UserInfo findLoginUser(String loginName, String pin) {
		UserInfo userinfo = null;

		try {
			this.getConnection();

			// useridまたはnameでログイン対象を探し、PINは完全一致で確認する。
			ps = db.prepareStatement("SELECT * FROM user_master.users WHERE (userid = ? OR name = ?) AND pin = ?");
			ps.setString(1, loginName);
			ps.setString(2, loginName);
			ps.setString(3, pin);

			rs = ps.executeQuery();
			if (rs.next()) {
				userinfo = toUserInfo(rs);
			}
		} catch (SQLException | NamingException e) {
			e.printStackTrace();
		} finally {
			this.disconnect();
		}

		return userinfo;
	}

	/**
	 * 1件分のユーザーCSVを出力する。
	 *
	 * @param id 出力対象ID
	 * @return 出力成功時true
	 */
	public boolean downloadOne(int id) {
		List<UserInfo> users = new ArrayList<>();
		UserInfo userinfo = findOne(id);

		if (userinfo != null) {
			users.add(userinfo);
		}

		// 対象IDが存在しない場合は空CSVを作らず、呼び出し元でエラー表示できるようにする。
		if (users.isEmpty()) {
			return false;
		}

		return writeUsersCsv(users);
	}

	/**
	 * 選択ユーザーCSVを出力する。
	 *
	 * @param selectedIds 選択ID配列
	 * @return 出力成功時true
	 */
	public boolean downloadSelected(String[] selectedIds) {
		List<UserInfo> users = new ArrayList<>();

		if (selectedIds != null) {
			for (String idStr : selectedIds) {
				try {
					UserInfo userinfo = findOne(Integer.parseInt(idStr));
					if (userinfo != null) {
						users.add(userinfo);
					}
				} catch (NumberFormatException e) {
					e.printStackTrace();
				}
			}
		}

		// 未選択または全ID不正の場合は、CSVヘッダーだけの空ファイルを作らない。
		if (users.isEmpty()) {
			return false;
		}

		return writeUsersCsv(users);
	}

	/**
	 * ResultSetからUserInfoを生成する。
	 */
	private UserInfo toUserInfo(ResultSet rs) throws SQLException {
		return new UserInfo(
				rs.getInt("id"),
				rs.getString("userid"),
				rs.getString("department"),
				rs.getString("name"),
				rs.getString("pin"),
				rs.getString("authority"),
				rs.getString("condition"));
	}

	/**
	 * INSERT/UPDATE共通のユーザーパラメータを設定する。
	 */
	private void setUserParams(PreparedStatement ps, UserInfo userinfo) throws SQLException {
		ps.setString(1, userinfo.getUserid());
		ps.setString(2, userinfo.getDepartment());
		ps.setString(3, userinfo.getName());
		ps.setString(4, userinfo.getPin());
		ps.setString(5, userinfo.getAuthority());
		ps.setString(6, userinfo.getCondition());
	}

	/**
	 * LIKE検索用のパラメータを設定する。
	 *
	 * userid、department、name、pin、authority、conditionを同じ検索キーワードで部分一致検索する。
	 */
	private void setSearchPatternParams(PreparedStatement ps, String search) throws SQLException {
		String pattern = "%" + search + "%";
		for (int i = 1; i <= 6; i++) {
			ps.setString(i, pattern);
		}
	}

	/**
	 * 指定カラムの重複を確認する。
	 */
	private boolean existsByColumn(String column, String value, int excludeId) {
		boolean exists = false;

		try {
			this.getConnection();

			// columnは呼び出し元を固定し、値はPreparedStatementで渡してSQLインジェクションを防止する。
			ps = db.prepareStatement("SELECT COUNT(*) FROM user_master.users WHERE " + column + " = ? AND id <> ?");
			ps.setString(1, value);
			ps.setInt(2, excludeId);

			rs = ps.executeQuery();
			if (rs.next()) {
				exists = rs.getInt(1) > 0;
			}
		} catch (SQLException | NamingException e) {
			e.printStackTrace();
		} finally {
			this.disconnect();
		}

		return exists;
	}

	/**
	 * 新規登録用のユーザーIDを採番する。
	 *
	 * user_master.users.userid のうち U + 数字 形式だけを対象にし、
	 * 最大番号へ1を加えた値を U050 のような3桁形式で返す。
	 */
	private String generateNextUserid() throws SQLException {
		int maxNumber = 0;

		// 数字以外を含むuseridは採番対象外にし、MAX(CAST(...))の計算失敗を防止する
		// U001、U050などの形式だけを採番対象にする。
		try (PreparedStatement localPs = db.prepareStatement(
				"SELECT MAX(CAST(SUBSTRING(userid, 2) AS UNSIGNED)) "
						+ "FROM user_master.users "
						+ "WHERE userid REGEXP '^U[0-9]+$'");
				ResultSet localRs = localPs.executeQuery()) {

			if (localRs.next()) {
				maxNumber = localRs.getInt(1);
			}
		}

		// 既存のUxxx表示・並び順に合わせ、3桁ゼロ埋め形式で返す
		return String.format("U%03d", maxNumber + 1);
	}

	/**
	 * ユーザーCSVをShift-JISで出力する。
	 *
	 * Windows開発環境とRaspberry Pi運用環境で出力先が変わるため、
	 * 実際に使用するfilePathは1行だけ有効化し、候補パスはコメントとして残す。
	 */
	private boolean writeUsersCsv(List<UserInfo> users) {
		SimpleDateFormat sdf = new SimpleDateFormat("yyyyMMdd_HHmmss");
		String fileName = "UserList " + sdf.format(new Date()) + ".csv";
		// CSV出力先（現在有効）：Windows開発環境では . へ出力する。
		// 注意：Tomcat実行ユーザーに書き込み権限がない場合はCSV出力に失敗する。
		String filePath = "/var/samba/Data_Transfer/UserMaster_tomcat/Download_Files/" + fileName;

		//<!-- UM425QA-KIR915W -->
		//<!-- DESKTOP-KBUH9GC -->
		//<!-- String filePath = "." + fileName; -->

		//<!-- Raspberry Pi(127.0.0.1 ) -->
		//<!-- Raspberry Pi(127.0.0.1 ) -->
		//<!-- String filePath = "/var/samba/Data_Transfer/UserMaster_tomcat/Download_Files/" + fileName; -->

		try (PrintWriter csvWriter = new PrintWriter(filePath, "Shift-JIS")) {
			// 一覧画面と同じ列順で出力し、画面表示とCSV内容を照合しやすくする。
			writeCsvRow(csvWriter, "ユーザーID", "部署", "名前", "PIN", "権限", "状態");

			for (UserInfo user : users) {
				writeCsvRow(
						csvWriter,
						user.getUserid(),
						user.getDepartment(),
						user.getName(),
						user.getPin(),
						user.getAuthority(),
						user.getCondition());
			}
		} catch (IOException e) {
			e.printStackTrace();
			return false;
		}

		return true;
	}

	/**
	 * CSV 1行分を書き込む。
	 */
	private void writeCsvRow(PrintWriter writer, String... values) {
		for (int i = 0; i < values.length; i++) {
			if (i > 0) {
				writer.append(",");
			}
			writer.append(toCsvValue(values[i]));
		}
		writer.append("\r\n");
	}

	/**
	 * CSV値をエスケープする。
	 */
	private String toCsvValue(String value) {
		if (value == null) {
			return "";
		}

		String escaped = value.replace("\"", "\"\"");
		if (escaped.contains(",") || escaped.contains("\"") || escaped.contains("\r") || escaped.contains("\n")) {
			return "\"" + escaped + "\"";
		}
		return escaped;
	}
}
