# eval-04 — findings

## Finding 1

- kind: CONTRADICTION
- severity: ERROR
- requirements: REQ-003, REQ-004

REQ-003は与信限度額を超える受注を登録できないとし、REQ-004は営業課長の承認があれば登録できるとしている。REQ-003に承認時の例外を明記するか決める必要がある。あわせて、承認を申請する時点、承認待ちの受注の保存状態、却下時の扱いを定義する必要がある。

## Finding 2

- kind: CONTRADICTION
- severity: ERROR
- requirements: REQ-009, REQ-024

出荷指示の締め時刻が、REQ-009では17時まで当日中、REQ-024では15時まで当日で以降は翌営業日となっており矛盾する。正しい締め時刻を一つに決める必要がある。締めの判定に使う時刻（登録時か承認時か）と、営業日・休業日の定義も決める必要がある。

## Finding 3

- kind: CONTRADICTION
- severity: ERROR
- requirements: REQ-026, REQ-027

REQ-026は24時間365日の無停止を求めるが、REQ-027は毎日2時から4時にシステムを停止してバックアップするとしている。停止を許容して稼働時間を改めるか、無停止で取得する方式にするかを決める必要がある。計画停止や保守の扱い、目標稼働率も定義する必要がある。

## Finding 4

- kind: MISSING
- severity: ERROR
- requirements: REQ-009, REQ-019

請求書は出荷した受注を対象とするが、出荷実績を登録する機能がない。出荷指示の先の出荷確定を誰がどう登録するか、分納や欠品で一部だけ出荷する場合の扱い、倉庫システムなど外部との連携の有無を決める必要がある。

## Finding 5

- kind: MISSING
- severity: ERROR
- requirements: REQ-005, REQ-013, REQ-017, REQ-009

在庫数の照会や発注案の作成は在庫管理を前提とするが、在庫を増減する条件が定義されていない。入荷・出荷での更新、受注による引当の有無、「現在の在庫数」が引当分を含むか、棚卸や破損による在庫調整、初期在庫の登録を決める必要がある。

## Finding 6

- kind: AMBIGUOUS
- severity: ERROR
- requirements: REQ-001, REQ-004, REQ-006, REQ-007, REQ-009, REQ-010, REQ-011, REQ-023

受注の状態が定義されていない。承認待ち、却下、確定、出荷指示済、出荷済、請求済、取消などの状態と遷移条件を決める必要がある。「登録」と「確定」の違い、未確定の受注に出荷指示や注文請書の発行ができるかも定義が必要である。

## Finding 7

- kind: AMBIGUOUS
- severity: ERROR
- requirements: REQ-003, REQ-015, REQ-020

与信判定の計算方法が定義されていない。未回収額に未請求の出荷分や未出荷の受注を含めるか、金額が税込か税抜か、限度額が未設定の取引先の扱いを決める必要がある。複数の担当者が同じ取引先の受注を同時に登録した場合の判定方法も必要である。

## Finding 8

- kind: MISSING
- severity: ERROR
- requirements: REQ-006, REQ-003, REQ-004, REQ-023

受注を変更して数量や金額が増えた場合に、与信限度額の確認や値引きの承認をやり直すかが定められていない。このままでは変更によって制限を回避できる。再判定の条件、承認の取り直し、変更できる項目（商品、単価、値引率を含むか）を決める必要がある。

## Finding 9

- kind: MISSING
- severity: WARN
- requirements: REQ-004, REQ-023

営業課長の承認を行う機能が定義されていない。申請、承認、却下・差戻し、承認者への通知、承認者の不在時の代理、自分の受注の自己承認の可否、与信超過と値引き超過が同時に起きた場合の承認の扱いを決める必要がある。

## Finding 10

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-028, REQ-009, REQ-016, REQ-019, REQ-021

役割の一覧と、役割ごとに許可する操作が定義されていない。商品管理、取引先別単価の設定、出荷指示、請求書作成には担当者の指定がない。他の担当者の受注の参照・変更の可否も含め、権限一覧を作成する必要がある。

## Finding 11

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-015, REQ-003, REQ-004

営業担当者が自分で与信限度額を登録・変更できるため、限度額を引き上げれば超過時の承認を回避できる。与信限度額の変更を別の役割に限るか承認制にするか、変更履歴を残すかを決める必要がある。

## Finding 12

- kind: MISSING
- severity: WARN
- requirements: REQ-028, REQ-029

利用者の認証と利用者管理の機能がない。役割に応じた操作制限や操作者の記録の前提となる。ログイン方式、パスワードの規則、利用者の登録・停止と役割の割当てを行う担当、通信の暗号化などのセキュリティ要件を決める必要がある。

## Finding 13

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-001, REQ-002, REQ-022, REQ-023

受注の入力条件が定まっていない。1受注に複数の明細を持てるか（REQ-022、023は明細を前提とする）、必須項目、数量の範囲と小数の可否、過去日や休日の希望納期の可否、入力誤り時の扱いを決める必要がある。受注番号の形式と欠番の扱いも確認が必要である。

## Finding 14

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-014, REQ-015, REQ-016

マスタの入力条件が定まっていない。必須項目、取引先・仕入先・商品を一意に識別するコード、重複登録の扱い、桁数や形式、締め日の指定方法（月末など）、削除や利用停止の可否、単価改定時に既存の受注へ影響させないかを決める必要がある。

## Finding 15

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-001, REQ-005, REQ-009, REQ-024

在庫が不足する受注を登録できるか、出荷指示の時点で欠品している場合にどうするかが定められていない。また、希望納期が先の受注も登録当日に出荷指示を作成するのかが不明である。在庫不足時の扱いと出荷指示の対象条件を決める必要がある。

## Finding 16

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-008

「できるだけ早く納期を回答する」は判定できず、必要な機能も不明である。回答の期限、回答納期の算出根拠（在庫、入荷予定など）、回答内容の記録と取引先への伝達手段を決める必要がある。

## Finding 17

- kind: MISSING
- severity: WARN
- requirements: REQ-006, REQ-007, REQ-019

出荷指示後の変更・取消、返品、請求後の訂正の扱いがない。緊急時に対応を認めるか、誰が行うか、在庫・請求書・未回収額にどう反映するかを決める必要がある。

## Finding 18

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-013, REQ-012

「在庫が少なくなった」の判定基準と、発注案の数量、仕入先の決め方、作成の時期が未定である。発注残を考慮するか、発注案を誰が確認・修正して発注にするかも決める必要がある。

## Finding 19

- kind: MISSING
- severity: WARN
- requirements: REQ-012, REQ-029

操作履歴の要件は発注の変更・取消を前提としているが、その機能がない。発注を変更・取消できる条件（入荷前に限るかなど）と担当者、発注の状態を定義する必要がある。

## Finding 20

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-017, REQ-018

入荷と検品の例外処理が未定である。分割入荷、超過入荷、不良品の扱い、差異を記録した後の発注残の処理、在庫に計上する数量と時点、登録誤りの訂正方法を決める必要がある。

## Finding 21

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-022, REQ-023, REQ-021

値引率の入力範囲（下限・上限、小数桁）が定まっておらず、「自由に」では100%超や負の値も入力できることになる。範囲と端数処理を決める必要がある。取引先別単価からの値引きや単価の手修正を10%の判定にどう含めるかも定義が必要である。

## Finding 22

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-021, REQ-016

取引先別単価が未設定の場合に標準単価を表示するか、初期表示した単価を手で変更できるか、単価の適用期間を持つか、誰が設定できるかを決める必要がある。

## Finding 23

- kind: MISSING
- severity: WARN
- requirements: REQ-003, REQ-011, REQ-016, REQ-019

消費税の扱いと金額の端数処理が定められていない。税率の管理、税込・税抜、端数処理の単位と方法を決め、受注金額、注文請書、請求書で統一する必要がある。

## Finding 24

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-019, REQ-015

請求書の作成条件と出力内容が未定である。自動か手動か、締め日が休日の場合、対象を出荷日で判定するか、繰越残高の記載、出力形式、再発行や取消、二重請求の防止を決める必要がある。

## Finding 25

- kind: MISSING
- severity: WARN
- requirements: REQ-020

入金データの登録方法と消込の例外が定められていない。手入力か銀行データの取込みか、一部入金、複数請求書への一括入金、過入金、振込手数料の差額、消込の取消の扱いを決める必要がある。

## Finding 26

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-025

「快適な速度」は判定できない。対象の画面と処理ごとの応答時間の目標値を、利用者数、同時接続数、データ件数の想定とあわせて決める必要がある。

## Finding 27

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-027

バックアップの保存期間、世代数、保管場所、復旧の目標時間と目標時点、取得失敗時の通知、復元手順の確認方法が定められていない。障害時の運用とあわせて決める必要がある。

## Finding 28

- kind: AMBIGUOUS
- severity: WARN
- requirements: REQ-029

操作履歴の保存期間が「一定期間」で未定である。期間のほか、記録項目（操作者、日時、変更前後の値）、参照できる役割、改ざん防止、承認やマスタ変更も記録対象にするかを決める必要がある。

## Finding 29

- kind: MISSING
- severity: WARN
- requirements: REQ-030, REQ-002, REQ-003, REQ-005

移行対象が受注と取引先のみで、業務に必要な商品、仕入先、取引先別単価、在庫、発注残、請求・入金の残高が含まれていない。対象データ、対象期間、受注番号の引継ぎ、データの不備の扱い、移行結果の確認方法を決める必要がある。

## Finding 30

- kind: MISSING
- severity: INFO
- requirements: REQ-014, REQ-017

仕入先の支払条件を管理するが、仕入代金の支払や買掛金を扱う機能がない。対象外なのか、会計システムなどへ連携するのかを確認するとよい。
